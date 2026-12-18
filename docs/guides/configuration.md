# Cấu hình và biến môi trường

> Trạng thái: Active · Cập nhật: 2026-12-17 · Module: `java-ai`, `tool-dev-desk-app`, `tool-core/*`, `java-infra/*`

Tài liệu này chỉ là bản đồ: biến thuộc prefix nào, module nào sở hữu, và code resolve giá trị ở đâu. Danh sách đầy đủ tên biến nằm ở `.env.example` (root). Bảng giá trị mặc định nằm ở README của module sở hữu, không chép lại ở đây.

## Quy tắc chung

- `dev.env` ở root chứa giá trị thật và không được commit. `.env.example` chỉ chứa tên biến. Không ghi secret vào docs, README hay test.
- `tools/run-jar.sh` nạp `dev.env` (đổi bằng `ENV_FILE=...`) rồi chạy jar. Xem [tools/README.md](../../tools/README.md).
- Spring Boot app đọc biến qua placeholder trong `application.yaml`, ví dụ `${DEV_DESK_PORT:8080}`; giá trị sau dấu `:` là default.
- Đường dẫn trong `DEV_DESK_PLUGINS_DIR` và `DEV_DESK_DATA_DIR` nên là đường dẫn tuyệt đối. `HubProperties` chuẩn hóa `~` và đường dẫn tương đối theo thư mục làm việc.

## Prefix, module sở hữu, nơi resolve

| Prefix / biến | Module sở hữu | Nơi code resolve | Giá trị và mặc định |
| --- | --- | --- | --- |
| `DEV_DESK_*` | `tool-dev-desk-app` | `src/main/resources/application.yaml` → `HubProperties` (prefix `hub`) | [README tool-dev-desk-app](../../modules/tool-dev-desk/tool-dev-desk-app/README.md#configuration) |
| `<PROVIDER>_API_KEY`, `<PROVIDER>_BASE_URL`, `LLM_*` | `java-ai` | `LlmProvider` (mỗi provider có `ProviderSpec`), đọc qua `LlmEnvConfig.lookup()` | [README java-ai](../../modules/java-infra/java-ai/README.md#configuration) |
| `HF_TOKEN` | `java-ai` | `LlmProvider.HUGGING_FACE` (`apiKeyEnv("HF_TOKEN")`) | Hugging Face đọc key từ `HF_TOKEN`, không theo mẫu `<PREFIX>_API_KEY` |
| `CLAUDE_CLI_*` | `java-ai` (`ClaudeCliChatModelFactory`) | `LlmProvider.CLAUDE_CHAT` (`extraEnv`) | `CLAUDE_CLI_PATH`, `CLAUDE_CLI_EFFORT`, `CLAUDE_CLI_TIMEOUT_SECONDS`, `CLAUDE_CLI_MAX_TURNS`, `CLAUDE_CLI_MAX_TOOL_ROUNDS` (model luôn nằm trong spec) |
| `DOCTRANS_MAX_CONCURRENCY`, `DOCTRANS_MAX_BATCH_UNITS`, `DOCTRANS_MAX_BATCH_CHARS` | `plugin-doc-trans` | `TranslatorFactory` | Gợi ý hiển thị ngay trên form của tool |
| `DEV_DESK_DEFAULT_MODEL` (model spec mặc định, dạng `provider:model[@effort]`; tên cũ `DOCTRANS_TRANSLATOR_MODEL` và `DOCTRANS_TRANSLATOR_PROVIDER` không còn được đọc, chỉ cảnh báo) | `plugin-doc-trans`, `plugin-tcm-book-trans`, `plugin-text-correction`, CLI `tool-doc-trans-tcm-core` | `TranslatorFactory`, `TcmLlmClientFactory`, `TextCorrectionTool`, `ChatSpecUtils` (đọc qua `LlmEnvConfig`, không qua `application.yaml`) | Giá trị chỉ có hiệu lực khi là một spec trong `LlmModel` (hoặc `claude-skill:...@medium` / `dummy` ở `plugin-doc-trans`); nếu không thì bị bỏ qua. Nếu thiếu: dropdown model chọn mục đầu danh sách (`plugin-doc-trans` dùng `dummy`) |
| `TCM_LLM_DEFAULT`, `TCM_LLM_<STEP>` (tên cũ `DOCTRANS_LLM_*` không còn được đọc) | `tool-doc-trans-tcm-core` | `ChatSpecUtils` (`ENV_DEFAULT`, `ENV_STEP_PREFIX`) | [README tcm-book-trans](../../modules/tool-core/tool-doc-trans-tcm-core/README.md#choosing-the-llm-per-step) |
| `DOCTRANS_CLAUDE_SKILL_MARKDOWN`, `DOCTRANS_CLAUDE_SKILL_DOCX`, `DOCTRANS_CLAUDE_SKILL_FILE`, `DOCTRANS_CLAUDE_SKILL_EFFORT`, `DOCTRANS_CLAUDE_SKILL_TIMEOUT_SECONDS`, `DOCTRANS_CLAUDE_SKILL_MAX_TURNS` | `plugin-doc-trans` | `TranslatorFactory` | Chỉ dùng khi spec của trường `model` là `claude-skill`: tên skill theo loại file (`.md`/`.txt`, `.docx`), model, effort và giới hạn của một lần chạy |
| `CLAUDE_CLI_CONCURRENCY` (tên cũ `DOCTRANS_CLAUDE_CLI_CONCURRENCY` không còn được đọc) | `java-ai` | `LlmChatUtils.CLAUDE_CLI_CONCURRENCY_ENV` | Số lời gọi Claude CLI song song |
| `TCM_CLAUDE_SKILL*` (tên cũ `MEDDOC_CLAUDE_SKILL*` không còn được đọc) | `tool-doc-trans-tcm-core` | `ClaudeSkillTranslator` | [README tcm-book-trans](../../modules/tool-core/tool-doc-trans-tcm-core/README.md#claude-skill-engine) |
| `ANTHROPIC_ADMIN_KEY`, `DEEPSEEK_API_KEY`, `GOOGLE_CLOUD_PROJECT`, `GEMINI_BILLING_*` | `java-ai` | từng `UsageProvider` | [README java-ai](../../modules/java-infra/java-ai/README.md#provider-usage) |
| `WEBDRIVER_*` | `java-selenium` | pool và `ChromeDriverUtils` | [README java-selenium](../../modules/java-infra/java-selenium/README.md) |
| `CRAWLER_MAX_URLS` | `plugin-crawler` | tool crawler | [README plugin-crawler](../../modules/tool-dev-desk/tool-dev-desk-plugins/plugin-crawler/README.md) |
| `PRICE_COMPARE_CONFIG`, `PRICE_COMPARE_LLM` | `tool-price-compare-core` | `PriceCompareConfig.CONFIG_ENV`, `PriceCompareApp` (`MODEL_ENV`) | [README tool-price-compare-core](../../modules/tool-core/tool-price-compare-core/README.md#config) |
| `OBSIDIAN_*` | `java-obsidian` | cấu hình Obsidian CLI/vault | [README java-obsidian](../../modules/java-infra/java-obsidian/README.md) |
| `TESSDATA_PATH` | `java-ocr` | Tesseract | [README java-ocr](../../modules/java-infra/java-ocr/README.md) |
| `AWS_*` | `java-aws`, `java-ai` (Bedrock) | AWS SDK, `LlmProvider.BEDROCK_CONVERSE` (`AWS_REGION`) | [README java-aws](../../modules/java-infra/java-aws/README.md) |
| `VAULT_ADDR`, `VAULT_TOKEN`, `VAULT_SECRET_PATH`, `VAULT_NAMESPACE` | `java-ai` | `VaultSecretSource`, gọi từ `LlmEnvConfig.lookup()` | [README java-ai](../../modules/java-infra/java-ai/README.md#configuration) |
| `DB_URL`, `DB_USER`, `DB_PASS` | `java-lib`, `java-jasper`, `java-liquibase` | mẫu kết nối DB | README module tương ứng |

## Thứ tự tra giá trị của `java-ai`

`LlmEnvConfig.lookup()` trả một hàm tra khóa theo thứ tự:

1. Biến môi trường (bỏ qua giá trị rỗng).
2. Secret KV v2 trong Vault, chỉ khi `VAULT_ADDR` được đặt (`VaultSecretSource`). Đọc một lần mỗi lần gọi `lookup()`, timeout 3 giây. Vault lỗi thì bỏ qua và rơi xuống bước 3; lỗi được nối vào `configHint()`.
3. File `llm.properties` trong lần lượt từng thư mục được truyền vào `LlmEnvConfig.of(...)`.

Biến `VAULT_*` chỉ đọc từ biến môi trường thật, không từ Vault hay `llm.properties`. Lý do chọn và cách chạy Vault: [docs/plans/2026-12-10-vault-secrets.md](../plans/2026-12-10-vault-secrets.md).

Trong Dev Desk, plugin truyền thư mục dữ liệu của plugin và thư mục cha (data root của hub), nên một file `llm.properties` ở data root phục vụ mọi plugin. Ví dụ: `AiUsageTool.init` gọi `LlmEnvConfig.of(dir, dir.getParent())`.

`LlmEnvConfig.defaultSpec(key, ignoredKey, valid)` trả về spec của `key` nếu hợp lệ, nếu không thì `null`; không còn provider hay model mặc định. Nếu `ignoredKey` (tên cũ) còn được đặt thì ghi cảnh báo.

## Khi thêm một biến cấu hình mới

1. Đọc nó ở đúng một nơi trong code (hằng số `ENV_*`), không rải chuỗi tên biến.
2. Thêm tên vào `.env.example` (không có giá trị thật).
3. Ghi biến và default vào README của module sở hữu.
4. Nếu là prefix mới, thêm một dòng vào bảng trên.
