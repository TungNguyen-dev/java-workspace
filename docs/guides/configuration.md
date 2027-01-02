# Cấu hình và biến môi trường

> Trạng thái: Active · Cập nhật: 2027-01-02 · Module: `java-ai`, `tool-dev-desk-app`, `tool-core/*`, `java-infra/*`, `java-sample-anthropic`

Tài liệu này chỉ là bản đồ: biến thuộc prefix nào, module nào sở hữu, và code resolve giá trị ở đâu. `.env.example` (root) liệt kê biến phải điền khi dùng tính năng tương ứng (dạng `NAME=`) và biến tuỳ chọn do project đặt tên (dạng comment `#NAME=default`). Bảng mô tả giá trị mặc định nằm ở README của module sở hữu, không chép lại ở đây.

## Quy tắc chung

- `dev.env` ở root chứa giá trị thật và không được commit. `.env.example` không chứa giá trị thật. Không ghi secret vào docs, README hay test.
- `tools/run-jar.sh` nạp `dev.env` (đổi bằng `ENV_FILE=...`) rồi chạy jar. Xem [tools/README.md](../../tools/README.md).
- Spring Boot app đọc biến qua placeholder trong `application.yaml`, ví dụ `${DEV_DESK_PORT:8080}`; giá trị sau dấu `:` là default.
- Đường dẫn trong `DEV_DESK_PLUGINS_DIR` và `DEV_DESK_DATA_DIR` nên là đường dẫn tuyệt đối. `HubProperties` chuẩn hóa `~` và đường dẫn tương đối theo thư mục làm việc.

## Prefix, module sở hữu, nơi resolve

| Prefix / biến | Module sở hữu | Nơi code resolve | Giá trị và mặc định |
| --- | --- | --- | --- |
| `DEV_DESK_*` | `tool-dev-desk-app` | `src/main/resources/application.yaml` → `HubProperties` (prefix `hub`) | [README tool-dev-desk-app](../../modules/tool/tool-dev-desk/tool-dev-desk-app/README.md#configuration) |
| `<PROVIDER>_API_KEY`, `<PROVIDER>_BASE_URL`, `LLM_*` | `java-ai` | `LlmProvider` (mỗi provider có `ProviderSpec`), đọc qua `LlmEnvConfig.lookup()` | [README java-ai](../../modules/java/java-infra/java-composite/java-ai/README.md#configuration) |
| `ANTHROPIC_API_KEY`, `ANTHROPIC_BASE_URL` (chạy `main` của sample: gọi API thật, tốn tiền; test không cần) | `java-sample-anthropic` | `AnthropicSampleUtils.clientFromEnv()` | [README java-sample-anthropic](../../modules/java/java-sample/java-sample-anthropic/README.md#running) |
| `HF_TOKEN` | `java-ai` | `LlmProvider.HUGGING_FACE` (`apiKeyEnv("HF_TOKEN")`) | Hugging Face đọc key từ `HF_TOKEN`, không theo mẫu `<PREFIX>_API_KEY` |
| `CLAUDE_CLI_*` | `java-ai` (`ClaudeCliChatModelFactory`), parse ở `ClaudeCliOptions` (`java-claude`) | `LlmProvider.CLAUDE_CLI` (`extraEnv`) | `CLAUDE_CLI_PATH`, `CLAUDE_CLI_TIMEOUT_SECONDS`, `CLAUDE_CLI_MAX_TURNS`, `CLAUDE_CLI_MAX_TOOL_ROUNDS` (model và effort lấy từ `LlmSettings`, không từ biến này) |
| `DOCTRANS_MAX_CONCURRENCY`, `DOCTRANS_MAX_BATCH_UNITS`, `DOCTRANS_MAX_BATCH_CHARS`, `DOCTRANS_PROMPT_DIR`, `DOCTRANS_PROMPT` | `plugin-doc-trans` | `TranslatorFactory` | [README plugin-doc-trans](../../modules/tool/tool-dev-desk/tool-dev-desk-plugins/plugin-doc-trans/README.md#configuration) |
| `DEV_DESK_DEFAULT_PROVIDER`, `DEV_DESK_DEFAULT_MODEL`, `DEV_DESK_DEFAULT_EFFORT`, `DEV_DESK_DEFAULT_TEMPERATURE` (LLM mặc định: provider như `deepseek`, model là một key của `LlmModel` như `deepseek-v4-flash`; effort và temperature tuỳ chọn) | `plugin-doc-trans`, `plugin-subtitle`, `plugin-tcm-book-trans`, `plugin-text-correction`, CLI `tool-doc-trans-tcm-core` | `TranslatorFactory`, `TcmLlmClientFactory`, `TextCorrectionTool`, `SubtitleTool`, `ChatSpecUtils` (đọc qua `LlmEnvConfig`, không qua `application.yaml`) | Giá trị sai (provider không chạy model đó, effort hoặc temperature không hợp lệ) báo lỗi nêu giá trị hợp lệ. Nếu thiếu: các dropdown để trống (`plugin-doc-trans` dùng `dummy`) |
| `TCM_LLM_DEFAULT_*`, `TCM_LLM_<STEP>_*` (hậu tố `_PROVIDER`, `_MODEL`, `_EFFORT`, `_TEMPERATURE`) | `tool-doc-trans-tcm-core` | `ChatSpecUtils` (`ENV_DEFAULT`, `ENV_STEP_PREFIX`) | [README tcm-book-trans](../../modules/tool/tool-core/tool-doc-trans-tcm-core/README.md#choosing-the-llm-per-step) |
| `DOCTRANS_CLAUDE_SKILL_FILE`, `DOCTRANS_CLAUDE_SKILL_TIMEOUT_SECONDS`, `DOCTRANS_CLAUDE_SKILL_MAX_TURNS` | `plugin-doc-trans` | `TranslatorFactory` | Chỉ dùng khi provider là `claude-cli` và có tên skill: file `SKILL.md` thay cho việc gọi skill theo tên, và giới hạn của một lần chạy |
| `CLAUDE_CLI_CONCURRENCY` | `java-ai` | `LlmChatUtils.CLAUDE_CLI_CONCURRENCY_ENV` | Số lời gọi Claude CLI song song |
| `TCM_GLOSSARY_DIR` | `tool-doc-trans-tcm-core` | `GlossarySourceUtils` (`ENV_GLOSSARY_DIR`) | [README tcm-book-trans](../../modules/tool/tool-core/tool-doc-trans-tcm-core/README.md#load-glossary) |
| `TCM_CLAUDE_SKILL*` | `tool-doc-trans-tcm-core` | `ClaudeSkillTranslator` | [README tcm-book-trans](../../modules/tool/tool-core/tool-doc-trans-tcm-core/README.md#claude-skill-engine) |
| `ANTHROPIC_ADMIN_KEY`, `DEEPSEEK_API_KEY`, `GOOGLE_CLOUD_PROJECT`, `GEMINI_BILLING_*` | `java-ai` | từng `UsageProvider` | [README java-ai](../../modules/java/java-infra/java-composite/java-ai/README.md#provider-usage) |
| `WEBDRIVER_*` | `java-selenium` | pool và `ChromeDriverUtils` | [README java-selenium](../../modules/java/java-infra/java-component/java-selenium/README.md) |
| `CRAWLER_MAX_URLS` | `plugin-crawler` | tool crawler | [README plugin-crawler](../../modules/tool/tool-dev-desk/tool-dev-desk-plugins/plugin-crawler/README.md) |
| `PRICE_COMPARE_CONFIG`, `PRICE_COMPARE_LLM_*` (`_PROVIDER`, `_MODEL`, `_EFFORT`, `_TEMPERATURE`) | `tool-price-compare-core` | `PriceCompareConfig.CONFIG_ENV`, `PriceCompareApp` (`MODEL_ENV`) | [README tool-price-compare-core](../../modules/tool/tool-core/tool-price-compare-core/README.md#config) |
| `OBSIDIAN_*` | `java-obsidian` | cấu hình Obsidian CLI/vault | [README java-obsidian](../../modules/java/java-infra/java-composite/java-obsidian/README.md) |
| `SUBTITLE_*` (gồm `SUBTITLE_LLM_*` cho CLI dịch phụ đề) | `tool-subtitle-core`, `plugin-subtitle` | `SubtitleConfig` (`ENV_*`) | [README tool-subtitle-core](../../modules/tool/tool-core/tool-subtitle-core/README.md#configuration) |
| `EMBEDDING_*`, `VECTOR_STORE_TYPE`, `CHROMA_*` | `java-embedding` | `EmbeddingProperties`, `VectorStoreProperties` | [README java-embedding](../../modules/java/java-infra/java-composite/java-embedding/README.md#configuration) |
| `FINANCE_*` (gồm `FINANCE_LLM_*`: `_PROVIDER`, `_MODEL`, `_EFFORT`, `_TEMPERATURE`) | `tool-finance-sync-core` | `FinanceSyncAssembler` | [README tool-finance-sync-core](../../modules/tool/tool-core/tool-finance-sync-core/README.md#run) |
| `TODO_*` | `tool-todo-core` | `TodoConfig` (`*_ENV`) | [README tool-todo-core](../../modules/tool/tool-core/tool-todo-core/README.md#run) |
| `AI_HISTORY_*` | `tool-ai-history-core` | `AiHistoryConfig` | [README tool-ai-history-core](../../modules/tool/tool-core/tool-ai-history-core/README.md#sources) |
| `CROSSREF_MAILTO` | `tool-citation-check-core` | `JdkHttpFetcher` (`MAILTO_ENV`) | [README tool-citation-check-core](../../modules/tool/tool-core/tool-citation-check-core/README.md#configuration) |
| `LOG4J_DEBUG`, `LOG4J_CONFIGURATION_FILE`, `LOG_LLM_DIR`, `LOG_LLM_LEVEL` | `java-logging` | Log4j2, `log4j2.xml` | [README java-logging](../../modules/java/java-base/java-logging/README.md#configuration) |
| `TESSDATA_PATH` | `java-ocr` | Tesseract | [README java-ocr](../../modules/java/java-infra/java-component/java-ocr/README.md) |
| `AWS_*` | `java-aws`, `java-ai` (Bedrock) | AWS SDK, `LlmProvider.BEDROCK_CONVERSE` (`AWS_REGION`) | [README java-aws](../../modules/java/java-infra/java-composite/java-aws/README.md) |
| `VAULT_ADDR`, `VAULT_TOKEN`, `VAULT_SECRET_PATH`, `VAULT_NAMESPACE` | `java-ai` | `VaultSecretSource`, gọi từ `LlmEnvConfig.lookup()` | [README java-ai](../../modules/java/java-infra/java-composite/java-ai/README.md#configuration) |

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
2. Thêm vào `.env.example` (không có giá trị thật): biến phải điền ở phần 1 dạng `NAME=`; biến tuỳ chọn do project đặt tên ở phần 2 dạng `#NAME=default`, default lấy từ code. Biến chuẩn tuỳ chọn của vendor hay nền tảng (`AWS_*`, `GOOGLE_*`, `VAULT_ADDR`, `LOG4J_*`, `*_BASE_URL` của vendor) không đưa vào.
3. Ghi biến và default vào README của module sở hữu.
4. Nếu là prefix mới, thêm một dòng vào bảng trên.
