# java-ai: từ cấu hình tới lời gọi LLM

> Trạng thái: Active · Cập nhật: 2027-01-02 · Module: `modules/java/java-infra/java-composite/java-ai`

`java-ai` là lớp duy nhất mà hầu hết tool dùng để gọi LLM. Bảng package nằm ở [README java-ai](../../modules/java/java-infra/java-composite/java-ai/README.md); tài liệu này mô tả luồng giữa chúng.

## Luồng dựng một lời gọi

```mermaid
flowchart LR
    env[env + llm.properties] --> lookup[LlmEnvConfig.lookup]
    lookup --> props[LlmClientProperties.fromEnv]
    prov[LlmProvider + ProviderSpec] --> props
    props --> utils[ChatModelUtils.create]
    utils --> fac[ChatModelFactory của provider]
    fac --> model[Spring AI ChatModel]
    model --> client[SpringAiLlmClient]
    client --> chat[LlmClientChat]
    chat --> cache[ChatCacheAdvisor]
```

1. **Chọn provider.** `LlmProvider.from(name)` chấp nhận tên linh hoạt (hoa/thường, `-` hoặc `_`, vài alias như `HF`, `GEMINI`). `LlmEnvConfig.defaultProvider(key)` chọn provider mặc định, xem [../guides/configuration.md](../guides/configuration.md).
2. **Dựng thuộc tính.** `LlmClientProperties` là record bất biến: provider, `baseUrl`, `apiKey`, `model`, `temperature`, `maxTokens`, `timeout` (mặc định 120 giây), `maxRetries`, `extra`. Constructor áp default của provider và ném `IllegalArgumentException` kèm tên biến cần đặt khi thiếu key, model hoặc base URL bắt buộc. `toString()` che API key.
3. **Dựng model.** `ChatModelUtils.create(properties)` chọn `ChatModelFactory` bằng một `switch` đầy đủ trên `LlmProvider`. Mọi endpoint tương thích OpenAI dùng chung `OpenAiCompatibleChatModelFactory`. Lý do không dùng auto-config: [ADR 0001](../decisions/0001-no-spring-ai-auto-configuration.md).
4. **Bọc client.** `SpringAiLlmClient` giữ `ChatModel` và một `ChatClient`, cung cấp `prompt(system, user[, options])` (điểm dựng request duy nhất), `chat`, `chatResponse`, `entity` (kết quả có kiểu) và `stream`, mỗi hàm có overload nhận `ChatOptions.Builder` cho từng lần gọi. `withAdvisors(...)` trả một client mới dùng chung `ChatModel` kèm advisor bổ sung: đây là cách duy nhất để gắn tính năng advanced, các method core không đổi. `SpringAiLlmClient` bọc `ChatModel` bằng `LlmCallLoggingChatModel` (package `log`) để log mọi lời gọi, xem [Log lời gọi](#log-lời-gọi). `LlmTimingAdvisor` không được gắn sẵn.
5. **Bọc chat.** `LlmClientChat` cài `TextChat` (chuỗi vào/ra) và có `withAdvisors(...)`. Usage không đi qua method core mà do `ChatUsageAdvisor` báo cho `ChatUsageListener` (observer).

## Lớp chat

| Thành phần | Vai trò |
| --- | --- |
| `TextChat` | Giao diện tối giản `chat(system, user)` mà tool dùng |
| `ChatReply` (`advisor.usage`) | Số liệu của một lời gọi: `inputTokens`, `cacheReadTokens`, `outputTokens`, `thinkingTokens`, `costUsd`; `truncated()` và `filtered()` suy ra từ `finishReason`; dựng bằng `ChatUsageUtils.replyOf(ChatResponse)` |
| `ChatUsageAdvisor`, `ChatUsageListener`, `ChatUsage` | Advisor đọc usage từ `ChatResponse` và báo cho listener; `ChatUsage` cộng dồn. Khi model ném `ChatModelFailure` (mang `ChatResponse` đã tốn) advisor báo lỗi kèm phần đã tính rồi ném lại nguyên nhân gốc |
| `ConfiguredChat` | Một `TextChat` kèm nhãn (`label`), mức song song và cờ Claude, dùng làm khóa cache và báo cáo; `LlmChatUtils.specKey` dựng phần khóa spec + endpoint |
| `ClaudeCliSessionChatModel` (`model`) | `ChatModel` giữ một phiên Claude CLI nhiều lượt, báo chi phí từng lượt (CLI chỉ trả tổng phiên); đi qua `ChatClient` nên nhận advisor như model khác |
| `SessionChat` | Hội thoại nhiều lượt trên Session Memory, xem [ADR 0002](../decisions/0002-spring-ai-session-memory.md) |
| `LlmChatUtils` | Helper dựng chat từ `LlmSettings` và môi trường; đọc biến `CLAUDE_CLI_CONCURRENCY` |

Token cache đã nằm sẵn trong prompt tokens mà Spring AI báo cho mọi provider, nên không cộng thêm lần nữa (commit `449dd6c` sửa lỗi đếm trùng).

## Log lời gọi

Mỗi lời gọi ghi một bản ghi `INFO` vào logger `LlmCallLogUtils.LOGGER_NAME`; nội dung bản ghi và cách cấu hình ở [README java-ai](../../modules/java/java-infra/java-composite/java-ai/README.md#llm-call-log).

- Log là decorator của `ChatModel`, không phải advisor: đây là ngoại lệ của quy tắc ở [Điểm mở rộng](#điểm-mở-rộng). Nằm dưới mọi advisor nên prompt được ghi là prompt thật gửi đi, mỗi vòng tool là một bản ghi, cache hit không bị ghi, và `ChatModelFailure` còn nguyên để lấy phần usage đã tốn.
- Skill không phải `ChatModel` nên `LlmSkillUtils` tự ghi bản ghi `skill`.
- Lỗi khi dựng hay ghi bản ghi chỉ log cảnh báo, không làm hỏng lời gọi.

## Cache câu trả lời

`ChatCacheAdvisor` (`advisor.cache`) là `CallAdvisor` gắn vào `ChatClient` bằng `withAdvisors`, nên lời gọi trúng cache không đi xuống model và cũng không bị `ChatUsageAdvisor` đếm (thứ tự trong `AdvisorOrder`). Khóa lấy từ `system` và `user` của prompt:

- Khóa là SHA-256 của `namespace`, `modelKey`, `system`, `user` (`CacheKeyUtils.sha256`), nên đổi model, prompt hay namespace đều là cache miss.
- `CacheMode` quyết định đọc/ghi: `mode.reads()`, `mode.writes()`, có `OFF`, `ON`, `REFRESH` (xóa rồi hỏi lại; nếu lần hỏi lại lỗi thì không phục hồi câu trả lời cũ).
- Câu trả lời mà sau khi `LlmOutputUtils.clean` chỉ còn rỗng thì không được lưu.
- `FileChatCache` lưu mỗi câu trả lời thành một file `<namespace>/<2 ký tự đầu của khóa>/<khóa>.txt`, ghi qua file tạm rồi move để tránh file dở. Lỗi cache chỉ log cảnh báo, không làm hỏng lần chạy.

## Provider, model, effort, temperature

Mọi nơi chọn LLM (cờ CLI `--provider/--model/--effort/--temperature`, các trường cùng tên của plugin Dev Desk, `FINANCE_LLM_*`, `TCM_LLM_*`, `DEV_DESK_DEFAULT_*`) đặt bốn giá trị riêng, gom thành `LlmSettings(provider, model, effort, temperature)`. Cú pháp chuỗi cũ `<model-key>[/<skill>][@<effort>]`, `--llm` và `CLAUDE_CLI_EFFORT` đã bỏ; cấu hình cũ còn sót bị báo lỗi kèm tên khoá thay thế (`LlmSettings.requireNoLegacy`). Tool đưa bốn chuỗi thô vào `LlmOptions` (CLI và form), `LlmOptions.settings(fallback)` điền trường còn thiếu từ giá trị mặc định rồi tạo `LlmSettings`; `java-ai` mới tạo client (`LlmClientUtils.create(LlmSettings, env)`, `LlmChatUtils.create(LlmSettings, env)`).

- `LlmModel` là catalog cố định, không gắn provider. Mỗi hằng có `key()` ghi rõ phiên bản (`claude-opus-5.6`, `claude-sonnet-5.6`, `claude-haiku-5.5`, `claude-fable-5.2`, `gemini-3.6-flash`, `deepseek-v4-flash`, `qwen3-4b`, `qwen2.5-3b`), `id()` và các effort nó nhận (`efforts()`): Claude `low` đến `max`, Gemini `low|medium|high`, DeepSeek `high|max`, Qwen không có.
- `LlmProvider` khai báo model nó chạy được (`models()`), có nhận effort không (`takesEffort()`) và nhiệt độ tối đa (`maxTemperature()`; `null` là không nhận). `ANTHROPIC` nhận 0 đến 1, các provider API khác 0 đến 2, provider Claude CLI không nhận temperature. `LlmSettings` kiểm tra ngay khi tạo: provider có chạy model đó không, effort và temperature có hợp lệ không; lỗi nêu giá trị hợp lệ.
- Claude CLI là một provider duy nhất, `claude-cli` (bộ model Claude, cấu hình `CLAUDE_CLI_*`; mỗi request là một lệnh `claude` độc lập). Effort trống thì Claude CLI dùng `medium`. Skill và session không phải provider mà là lựa chọn của tool (`--skill`, `--claude-session` hoặc trường tương ứng trên form). Tên cũ `claude-chat`, `claude-session`, `claude-skill` bị `LlmProvider.from` từ chối kèm tên thay thế.
- Effort đi tới từng backend qua factory: Claude CLI `--effort`, Anthropic `effort(...)`, OpenAI-compatible `reasoningEffort(...)`, Gemini `thinkingLevel(...)`, DeepSeek `reasoningEffort(...)`.
- Model id của mỗi hằng `LlmModel` lấy trực tiếp từ thư viện chính thức, không viết tay: `com.anthropic.models.messages.Model`, `DeepSeekApi.ChatModel`, `GoogleGenAiChatModel.ChatModel`, `OllamaModel`. Chỉ viết tay khi thư viện không có hằng; nâng thư viện mà đổi hoặc bỏ hằng thì compile lỗi ngay, và `LlmModelTest` so từng id với thư viện. Provider chưa có model nào (OpenAI, Groq, Bedrock, ...) chưa dùng được từ tool.
- Các plugin Dev Desk đưa `LlmProvider.modelKeysByProvider()` và `LlmModel.effortKeysByModel()` (lấy qua `LlmCatalogUtils` của `tool-llm-core`) vào các trường `enum:...` (`LlmParamUtils`): model chỉ hiện theo provider đã chọn, effort theo model, và form lẫn MCP từ chối giá trị ngoài danh sách.
- `LlmEnvConfig.defaultSettings(prefix)` đọc `<prefix>_PROVIDER/_MODEL/_EFFORT/_TEMPERATURE` từ biến môi trường (hoặc `llm.properties`); `requireSettings(prefix, provider, model, effort, temperature)` gộp giá trị từ form với mặc định đó và ném lỗi nêu tên biến cần đặt khi vẫn thiếu; `defaultSettingsOrNull` trả `null` khi chưa đặt provider và model, còn giá trị đặt sai thì báo lỗi (không tự chọn provider theo API key).
- Cache key của câu trả lời LLM tính từ `LlmSettings.toString()` (`provider:model-id[@effort][~temperature]`, `LlmChatUtils.specKey`), không từ tên hằng. Dùng `--effort` thay cho `CLAUDE_CLI_EFFORT` làm khóa có thêm `@effort`, nên cache cũ miss một lần. Đổi tên `claude-chat` thành `claude-cli` cũng làm cache cũ của Claude CLI miss một lần.

Cấu hình workflow dịch giáo trình (thêm lựa chọn skill và session của `claude-cli`): [README tcm-book-trans](../../modules/tool/tool-core/tool-doc-trans-tcm-core/README.md#choosing-the-llm-per-step).

## Claude

Hai đường riêng cho Claude:

- `LlmProvider.ANTHROPIC`: qua Spring AI. Từ Spring AI 2.1 xác thực bằng `Authorization: Bearer`.
- `LlmProvider.CLAUDE_CLI`: `ClaudeCliChatModel` chạy Claude Code CLI như một `ChatModel`; cấu hình bằng `CLAUDE_CLI_PATH`, `CLAUDE_CLI_TIMEOUT_SECONDS`, effort lấy từ `LlmSettings`. Phần gọi tiến trình, đọc cấu hình CLI và cộng cost, token giữa các lượt nằm ở `java-claude`; `java-ai` chỉ adapt sang Spring AI. Process `claude` không nhận `ANTHROPIC_API_KEY`, `ANTHROPIC_AUTH_TOKEN` và `ANTHROPIC_BASE_URL`, xem [README java-claude](../../modules/java/java-infra/java-component/java-claude/README.md#authentication).
  - Khi `stream`, text nằm trong các chunk delta. Response cuối có text rỗng, chỉ mang usage và `finishReason`, nên caller phải nối các chunk thay vì đọc response cuối.
  - `CLAUDE_CLI_TIMEOUT_SECONDS` bao cả trường hợp CLI ngừng đọc stdin, vì prompt được ghi trên một thread riêng (`ClaudeCliProcess`).
  - `CLAUDE_CLI_MAX_TURNS` (mặc định không giới hạn) truyền `--max-turns`; vượt giới hạn thì lỗi `error_max_turns` và vẫn giữ số liệu chi phí. Structured output chạy được với giá trị `1`. Skill dịch med-doc dùng biến riêng `TCM_CLAUDE_SKILL_MAX_TURNS`. Cờ này chỉ giới hạn trong một lần gọi CLI.
  - `CLAUDE_CLI_MAX_TOOL_ROUNDS` (mặc định không giới hạn, ghi đè từng request bằng `ClaudeCliChatOptions.maxToolRounds`) chặn vòng tool của Spring AI qua `ClaudeCliChatModel`, vì `ToolCallingAdvisor` không có giới hạn riêng. Khi reply đòi vòng thứ `n + 1`, `call` ném `ChatModelFailure` bọc `ToolRoundLimitException`, mang chi phí của mọi vòng đã chạy kể cả vòng vừa gọi.
  - Trong vòng tool, response cuối (hoặc `ChatModelFailure` khi một vòng lỗi với `ClaudeCliFailure`) mang chi phí của cả vòng lặp; không tự cộng thêm chi phí từng vòng.
  - Phiên nhiều lượt: `ClaudeCliSessionChatModel.create(settings, env)` (chỉ nhận `claude-cli`) mở phiên mới sau mỗi lượt lỗi. `ClaudeCliSession` (`java-claude`) cũng đổi session id khi lượt đầu lỗi, vì CLI có thể đã tạo phiên trước khi lỗi nên retry không được dùng lại id cũ.
- Chạy skill của Claude Code không phải lời gọi chat nên không đi qua `LlmClient`: dùng package `skill`, `LlmSkillUtils.create(settings, env, prefix)` (chỉ nhận `claude-cli`) rồi `LlmSkillClient.run(LlmSkillRequest)`, trong đó tên skill là input của request. `ClaudeSkillDocumentTranslator` gọi skill qua API này.

## Điểm mở rộng

- Thêm provider: [../guides/add-llm-provider.md](../guides/add-llm-provider.md).
- Thêm lớp bọc chat mới: cài `TextChat` và đặt trong `chat`. Tính năng chạy quanh lời gọi (cache, usage) viết thành `CallAdvisor`/`StreamAdvisor` trong `advisor`, gắn bằng `withAdvisors`. Riêng log lời gọi là decorator `ChatModel`, xem [Log lời gọi](#log-lời-gọi).
