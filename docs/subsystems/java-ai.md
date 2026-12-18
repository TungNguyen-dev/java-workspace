# java-ai: từ cấu hình tới lời gọi LLM

> Trạng thái: Active · Cập nhật: 2026-12-17 · Module: `modules/java-infra/java-ai`

`java-ai` là lớp duy nhất mà hầu hết tool dùng để gọi LLM. Bảng package nằm ở [README java-ai](../../modules/java-infra/java-ai/README.md); tài liệu này mô tả luồng giữa chúng.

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
    chat --> cache[CachingTextChat]
```

1. **Chọn provider.** `LlmProvider.from(name)` chấp nhận tên linh hoạt (hoa/thường, `-` hoặc `_`, vài alias như `HF`, `GEMINI`). `LlmEnvConfig.defaultProvider(key)` chọn provider mặc định, xem [../guides/configuration.md](../guides/configuration.md).
2. **Dựng thuộc tính.** `LlmClientProperties` là record bất biến: provider, `baseUrl`, `apiKey`, `model`, `temperature`, `maxTokens`, `timeout` (mặc định 120 giây), `maxRetries`, `extra`. Constructor áp default của provider và ném `IllegalArgumentException` kèm tên biến cần đặt khi thiếu key, model hoặc base URL bắt buộc. `toString()` che API key.
3. **Dựng model.** `ChatModelUtils.create(properties)` chọn `ChatModelFactory` bằng một `switch` đầy đủ trên `LlmProvider`. Mọi endpoint tương thích OpenAI dùng chung `OpenAiCompatibleChatModelFactory`. Lý do không dùng auto-config: [ADR 0001](../decisions/0001-no-spring-ai-auto-configuration.md).
4. **Bọc client.** `SpringAiLlmClient` giữ `ChatModel` và một `ChatClient`, cung cấp `chat` (chuỗi, `Prompt`, hoặc entity có kiểu) và `stream`; log thời gian ở mức debug.
5. **Bọc chat.** `LlmClientChat` cài cả `TextChat` (chuỗi vào/ra) lẫn `MeteredChat` (`chatWithUsage` trả `ChatReply` có token, chi phí, `finishReason`, `reasoning`).

## Lớp chat

| Thành phần | Vai trò |
| --- | --- |
| `TextChat` | Giao diện tối giản `chat(system, user)` mà tool dùng |
| `MeteredChat` / `ChatReply` | Thêm số liệu: `inputTokens`, `cacheReadTokens`, `outputTokens`, `thinkingTokens`, `costUsd`; `truncated()` và `filtered()` suy ra từ `finishReason` |
| `MeteringChat`, `MeteredChatException` | Cộng dồn usage; `MeteredChatException` mang theo `ChatReply` đã tính khi lời gọi lỗi |
| `ConfiguredChat` | Một `TextChat` kèm nhãn (`label`), mức song song và cờ Claude, dùng làm khóa cache và báo cáo; `LlmChatUtils.specKey` dựng phần khóa spec + endpoint |
| `ClaudeCliSessionChat` | Hội thoại nhiều lượt trong một phiên Claude CLI, báo chi phí từng lượt (CLI chỉ trả tổng phiên) |
| `SessionChat` | Hội thoại nhiều lượt trên Session Memory, xem [ADR 0002](../decisions/0002-spring-ai-session-memory.md) |
| `LlmChatUtils` | Helper dựng chat từ `LlmSpec` và môi trường; đọc biến `CLAUDE_CLI_CONCURRENCY` |

Token cache đã nằm sẵn trong prompt tokens mà Spring AI báo cho mọi provider, nên không cộng thêm lần nữa (commit `449dd6c` sửa lỗi đếm trùng).

## Cache câu trả lời

`CachingTextChat` bọc một `TextChat` khác:

- Khóa là SHA-256 của `namespace`, `modelKey`, `system`, `user` (`CacheKeyUtils.sha256`), nên đổi model, prompt hay namespace đều là cache miss.
- `CacheMode` quyết định đọc/ghi: `mode.reads()`, `mode.writes()`, có `OFF`, `ON`, `REFRESH` (xóa rồi hỏi lại; nếu lần hỏi lại lỗi thì không phục hồi câu trả lời cũ).
- Câu trả lời mà sau khi `LlmOutputUtils.clean` chỉ còn rỗng thì không được lưu.
- `FileChatCache` lưu mỗi câu trả lời thành một file `<namespace>/<2 ký tự đầu của khóa>/<khóa>.txt`, ghi qua file tạm rồi move để tránh file dở. Lỗi cache chỉ log cảnh báo, không làm hỏng lần chạy.

## Model key

Mọi nơi chọn LLM (CLI `--llm`, các trường `model` của plugin Dev Desk, `FINANCE_LLM_MODEL`, `TCM_LLM_*`) dùng chung một key của enum `LlmModel`, parse bởi `LlmChoice.parse`: `<model-key>[/<skill>][@<effort>]`. Tool không import `LlmProvider`, `LlmSpec.parse` hay tên provider; `java-ai` đổi key thành `LlmSpec` (provider, model id, effort) rồi mới tạo client (`LlmClientUtils.create(LlmChoice, env)`, `LlmChatUtils.create(LlmChoice, env)`).

- Key ghi rõ phiên bản: `claude-chat-sonnet-5.5`, `anthropic-opus-5.5`, `deepseek-v4-flash`, `gemini-3.6-flash`, `ollama-qwen3-4b`, `ollama-openai-qwen2.5-3b`. Dạng `provider:model` và key lạ bị từ chối, thông báo kèm danh sách key hợp lệ (`LlmModel.of`).
- `@effort` (`low|medium|high|xhigh|max`) chỉ có cho key `claude-*` (chạy qua Claude CLI): `claude-chat-opus-5.5@high`. Không ghi thì effort lấy từ `CLAUDE_CLI_EFFORT`, mặc định `medium`.
- `/skill` chỉ có cho `claude-skill-*`: `claude-skill-opus-5.5/dich-sach-dong-y@high`. Tên skill trong key ưu tiên hơn biến môi trường.
- `LlmModel` có ba nhóm hằng Claude riêng: `CLAUDE_CHAT_*`, `CLAUDE_SKILL_*`, `CLAUDE_SESSION_*` (cùng provider `CLAUDE_CHAT`, khác `engineName()`); `ANTHROPIC_*` lấy id API từ `com.anthropic.models.messages.Model` của SDK Anthropic; còn lại là DeepSeek, Gemini, Ollama. `keys()` không gồm engine; `engineKeys("claude-skill")` hay `engineKeys("claude-session")` trả key engine. Thêm model Claude mới: thêm đủ ba hằng chat, skill, session. Provider chưa có hằng `LlmModel` (OpenAI, Groq, Bedrock, ...) chưa dùng được từ tool.
- Model id của mỗi hằng `LlmModel` lấy trực tiếp từ thư viện chính thức, không viết tay: `com.anthropic.models.messages.Model` (Claude chat, skill, session và `ANTHROPIC_*`), `DeepSeekApi.ChatModel`, `GoogleGenAiChatModel.ChatModel`, `OllamaModel`. Chỉ viết tay khi thư viện không có hằng; nâng thư viện mà đổi hoặc bỏ hằng thì compile lỗi ngay, và `LlmModelTest` so từng id với thư viện.
- Các plugin Dev Desk đưa `keys()` vào type `enum:...` của trường `model`, nên form và MCP chỉ nhận giá trị trong danh sách. CLI và `TCM_LLM_*` cũng chỉ nhận key.
- Tên Claude viết gọn (`opus-5.5`) trong `LlmModel` được `LlmSpec` đổi thành `claude-opus-5-5` cho `claude-chat` và `anthropic`.
- `LlmEnvConfig.defaultSpec(key, valid)` đọc key mặc định từ biến môi trường (hoặc `llm.properties`), trả về `null` nếu thiếu hoặc không hợp lệ (không tự chọn provider theo API key).
- Cache key của câu trả lời LLM vẫn tính từ `LlmSpec` đã resolve (`LlmChatUtils.specKey`), không từ chuỗi key, nên đổi tên key không làm mất cache.

Key của workflow dịch giáo trình (thêm `claude-skill-*` và `claude-session-*`): [README tcm-book-trans](../../modules/tool-core/tool-doc-trans-tcm-core/README.md#choosing-the-llm-per-step).

## Claude

Hai đường riêng cho Claude:

- `LlmProvider.ANTHROPIC`: qua Spring AI. Từ Spring AI 2.1 xác thực bằng `Authorization: Bearer`.
- `LlmProvider.CLAUDE_CHAT`: `ClaudeCliChatModel` chạy Claude Code CLI như một `ChatModel`; cấu hình bằng `CLAUDE_CLI_PATH`, `CLAUDE_CLI_EFFORT`, `CLAUDE_CLI_TIMEOUT_SECONDS`. Phần gọi tiến trình nằm ở `java-claude-code`.
  - Khi `stream`, text nằm trong các chunk delta. Response cuối có text rỗng, chỉ mang usage và `finishReason`, nên caller phải nối các chunk thay vì đọc response cuối.
  - `CLAUDE_CLI_TIMEOUT_SECONDS` bao cả trường hợp CLI ngừng đọc stdin, vì prompt được ghi trên một thread riêng (`ClaudeCliProcess`).
  - `CLAUDE_CLI_MAX_TURNS` (mặc định không giới hạn) truyền `--max-turns`; vượt giới hạn thì lỗi `error_max_turns` và vẫn giữ số liệu chi phí. Structured output chạy được với giá trị `1`. Skill dịch med-doc dùng biến riêng `TCM_CLAUDE_SKILL_MAX_TURNS`. Cờ này chỉ giới hạn trong một lần gọi CLI.
  - `CLAUDE_CLI_MAX_TOOL_ROUNDS` (mặc định không giới hạn, ghi đè từng request bằng `ClaudeCliChatOptions.maxToolRounds`) chặn vòng tool của Spring AI qua `ClaudeCliChatModel`, vì `ToolCallingAdvisor` không có giới hạn riêng. Khi reply đòi vòng thứ `n + 1`, `call` ném `MeteredChatException` bọc `ToolRoundLimitException`, mang chi phí của mọi vòng đã chạy kể cả vòng vừa gọi. `ClaudeToolUtils.runTools` (`java-claude-code`) vẫn không bị chặn.
  - Trong vòng tool, response cuối (hoặc `MeteredChatException` khi một vòng lỗi với `ClaudeCliFailure`) mang chi phí của cả vòng lặp; không tự cộng thêm chi phí từng vòng.
  - Phiên nhiều lượt: `ClaudeCliSessionChat` mở phiên mới sau mỗi lượt lỗi. `ClaudeCliSession` (`java-claude-code`) cũng đổi session id khi lượt đầu lỗi, vì CLI có thể đã tạo phiên trước khi lỗi nên retry không được dùng lại id cũ.
- Cần tính năng của SDK (prompt caching, đếm token): dùng trực tiếp [java-claude-code](../../modules/java-infra/java-claude-code/README.md).

## Điểm mở rộng

- Thêm provider: [../guides/add-llm-provider.md](../guides/add-llm-provider.md).
- Thêm lớp bọc chat mới: cài `TextChat` (và `MeteredChat` nếu có số liệu) và đặt trong `chat`.
