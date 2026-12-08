# Cấu hình và biến môi trường

> Trạng thái: Active · Cập nhật: 2026-12-06 · Module: `java-ai`, `tool-dev-desk-app`, `java-tool/*`, `java-infra/*`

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
| `<PROVIDER>_API_KEY`, `<PROVIDER>_MODEL`, `<PROVIDER>_BASE_URL`, `LLM_*` | `java-ai` | `LlmProvider` (mỗi provider có `ProviderSpec`), đọc qua `LlmEnvConfig.lookup()` | [README java-ai](../../modules/java-infra/java-ai/README.md#configuration) |
| `HF_TOKEN` | `java-ai` | `LlmProvider.HUGGING_FACE` (`apiKeyEnv("HF_TOKEN")`) | Hugging Face đọc key từ `HF_TOKEN`, không theo mẫu `<PREFIX>_API_KEY` |
| `CLAUDE_CLI_*` | `java-ai` (`ClaudeCliChatModelFactory`) | `LlmProvider.CLAUDE_CLI` (`extraEnv`) | `CLAUDE_CLI_PATH`, `CLAUDE_CLI_EFFORT`, `CLAUDE_CLI_TIMEOUT_SECONDS`, `CLAUDE_CLI_MAX_TURNS`, `CLAUDE_CLI_MODEL` |
| `DOCTRANS_TRANSLATOR_PROVIDER`, `DOCTRANS_MAX_CONCURRENCY`, `DOCTRANS_MAX_BATCH_UNITS`, `DOCTRANS_MAX_BATCH_CHARS` | `plugin-docs-trans` | `TranslatorFactory` | Gợi ý hiển thị ngay trên form của tool |
| `DOCTRANS_TRANSLATOR_PROVIDER` (mặc định provider) | `plugin-med-doc-trans`, `plugin-text-correction` | `MedLlmClientFactory`, `TextCorrectionTool` | Nếu thiếu: provider đầu tiên có API key |
| `DOCTRANS_LLM_DEFAULT`, `DOCTRANS_LLM_<STEP>` | `tool-med-doc-trans-core` | `ChatSpecUtils` (`ENV_DEFAULT`, `ENV_STEP_PREFIX`) | [README med-doc-trans](../../modules/java-tool/tool-med-doc-trans-core/README.md#choosing-the-llm-per-step) |
| `DOCTRANS_CLAUDE_CLI_CONCURRENCY` | `java-ai` | `LlmChatUtils.CLAUDE_CLI_CONCURRENCY_ENV` | Số lời gọi Claude CLI song song |
| `MEDDOC_*` | `tool-med-doc-trans-core` | `TranslateEngine`, `ClaudeSkillTranslator` | [README med-doc-trans](../../modules/java-tool/tool-med-doc-trans-core/README.md#claude-skill-engine) |
| `doctrans.translator.*` (không phải env) | `tool-document-translation-app` | `TranslatorConfig` (`@ConfigurationProperties("doctrans.translator")`) | `provider` mặc định `google-genai`; cấu hình theo từng provider ở `llm.<provider>` |
| `LOG_LEVEL_DOCTRANS` | `tool-document-translation-app` | cấu hình log của app | Mức log |
| `ANTHROPIC_ADMIN_KEY`, `DEEPSEEK_API_KEY`, `GOOGLE_CLOUD_PROJECT`, `GEMINI_BILLING_*` | `java-ai-usage` | từng `UsageProvider` | [README java-ai-usage](../../modules/java-infra/java-ai-usage/README.md#providers) |
| `WEBDRIVER_*` | `java-selenium` | pool và `ChromeDriverUtils` | [README java-selenium](../../modules/java-infra/java-selenium/README.md) |
| `CRAWLER_MAX_URLS` | `plugin-crawler` | tool crawler | [README plugin-crawler](../../modules/tool-dev-desk/tool-dev-desk-plugins/plugin-crawler/README.md) |
| `OBSIDIAN_*` | `java-obsidian` | cấu hình Obsidian CLI/vault | [README java-obsidian](../../modules/java-infra/java-obsidian/README.md) |
| `TESSDATA_PATH` | `java-ocr` | Tesseract | [README java-ocr](../../modules/java-infra/java-ocr/README.md) |
| `AWS_*` | `java-aws`, `java-ai` (Bedrock) | AWS SDK, `LlmProvider.BEDROCK_CONVERSE` (`AWS_REGION`) | [README java-aws](../../modules/java-infra/java-aws/README.md) |
| `DB_URL`, `DB_USER`, `DB_PASS` | `java-lib`, `java-jasper`, `java-liquibase` | mẫu kết nối DB | README module tương ứng |

## Thứ tự tra giá trị của `java-ai`

`LlmEnvConfig.lookup()` trả một hàm tra khóa theo thứ tự:

1. Biến môi trường (bỏ qua giá trị rỗng).
2. File `llm.properties` trong lần lượt từng thư mục được truyền vào `LlmEnvConfig.of(...)`.

Trong Dev Desk, plugin truyền thư mục dữ liệu của plugin và thư mục cha (data root của hub), nên một file `llm.properties` ở data root phục vụ mọi plugin. Ví dụ: `AiUsageTool.init` gọi `LlmEnvConfig.of(dir, dir.getParent())`.

`LlmEnvConfig.defaultProvider(key)` chọn provider mặc định: giá trị của `key` nếu hợp lệ, nếu không thì provider đầu tiên trong `LlmEnvConfig.PROVIDERS` có API key, nếu không có thì provider đầu danh sách (`deepseek`).

## Khi thêm một biến cấu hình mới

1. Đọc nó ở đúng một nơi trong code (hằng số `ENV_*`), không rải chuỗi tên biến.
2. Thêm tên vào `.env.example` (không có giá trị thật).
3. Ghi biến và default vào README của module sở hữu.
4. Nếu là prefix mới, thêm một dòng vào bảng trên.
