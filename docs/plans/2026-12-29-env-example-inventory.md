# Plan: .env.example theo biến bắt buộc và biến do project tự đặt

> Trạng thái: Done · Cập nhật: 2026-12-30 · Module: `.env.example`, `docs/`, README các module

## Context

`.env.example` chỉ có 18 biến phải điền, nên không nhìn được project đọc những biến nào. Cần liệt kê theo hai tiêu chí: biến do source code tự đặt, và biến bắt buộc (ví dụ AI key).

Plan này thay quyết định "không đưa biến tuỳ chọn vào, kể cả dạng comment" của [2026-12-25-trim-env-example.md](2026-12-25-trim-env-example.md).

Khảo sát cho thấy không biến nào bắt buộc vô điều kiện: Dev Desk khởi động được khi không có biến nào; AI key chỉ cần cho provider đang chọn và có thể lấy từ Vault hoặc `llm.properties`. Riêng `plugin-doc-trans` (`TranslatorFactory.lookup()`) không đọc Vault. Cả 18 biến hiện có đều còn được code đọc.

## Hướng làm

`.env.example` có hai phần. Phần 1 là biến bắt buộc có điều kiện, để dạng `NAME=`. Phần 2 là biến tuỳ chọn do project đặt tên, để dạng `#NAME=default` (default lấy từ code), vì biến rỗng có thể ghi đè default của Spring (chưa kiểm chứng). File phải `source` được bằng bash và đọc được bằng `run.cmd`: không có khoảng trắng quanh `=`, không dùng `<`, `>`, `$` trong giá trị.

### Phần 1: bắt buộc (khi dùng đúng tính năng)

| Nhóm | Biến |
| --- | --- |
| LLM mặc định của Dev Desk | `DEV_DESK_DEFAULT_PROVIDER`, `DEV_DESK_DEFAULT_MODEL` |
| AI key, theo provider đang chọn | `DEEPSEEK_API_KEY`, `ANTHROPIC_API_KEY`, `OPENAI_API_KEY`, `GEMINI_API_KEY`, `HF_TOKEN`, `MISTRAL_AI_API_KEY`, `GROQ_API_KEY`, `OPENROUTER_API_KEY`, `TOGETHER_API_KEY`, `NVIDIA_API_KEY`, `PERPLEXITY_API_KEY`, `XAI_API_KEY` |
| Provider custom | `LLM_BASE_URL` |
| CLI phụ đề, giá, TCM | `SUBTITLE_LLM_PROVIDER`/`_MODEL`, `PRICE_COMPARE_LLM_PROVIDER`/`_MODEL`, `TCM_LLM_DEFAULT_PROVIDER`/`_MODEL` (khi không dùng flag hoặc mặc định của Dev Desk) |
| Theo tool | `SUBTITLE_WHISPER_MODEL`, `TODO_VAULT_DIR`, `FINANCE_IMAP_HOST`, `FINANCE_IMAP_USER`, `FINANCE_IMAP_PASSWORD`, `DB_URL`, `DB_USER`, `DB_PASS`, `TESSDATA_PATH` |

`claude-cli`, `ollama`, `bedrock`, `lm-studio`, `vllm` không cần key; `claude-cli` không dùng `ANTHROPIC_API_KEY`.

### Phần 2: do project tự đặt, tuỳ chọn

| Nhóm | Biến |
| --- | --- |
| Dev Desk | `DEV_DESK_PORT`, `_BIND_ADDRESS`, `_PASSWORD`, `_USERNAME`, `_MCP_ENABLED`, `_PLUGINS_DIR`, `_DATA_DIR`, `_WATCH`, `_ALLOWED_PLUGINS`, `_SHOW_EXPERIMENTAL`, `_DEFAULT_EFFORT`, `_DEFAULT_TEMPERATURE` |
| LLM theo prefix (`_PROVIDER`, `_MODEL`, `_EFFORT`, `_TEMPERATURE`) | `TCM_LLM_DEFAULT`, `TCM_LLM_CORRECT_TEXT`, `TCM_LLM_TRANSLATE`, `TCM_LLM_REFINE_TRANSLATION`, `TCM_LLM_FORMAT_FORMULAS`, `SUBTITLE_LLM`, `PRICE_COMPARE_LLM`, `FINANCE_LLM` |
| Claude CLI và skill | `CLAUDE_CLI_PATH`, `_TIMEOUT_SECONDS`, `_MAX_TURNS`, `_MAX_TOOL_ROUNDS`, `_CONCURRENCY`; `TCM_CLAUDE_SKILL`, `_FILE`, `_TIMEOUT_SECONDS`, `_MAX_TURNS`; `DOCTRANS_CLAUDE_SKILL_FILE`, `_TIMEOUT_SECONDS`, `_MAX_TURNS` |
| Provider và base URL do project đặt tên | `LLM_API_KEY`, `LM_STUDIO_API_KEY`, `LM_STUDIO_BASE_URL`, `VLLM_API_KEY`, `VLLM_BASE_URL`, `OLLAMA_BASE_URL`, `OLLAMA_NATIVE_BASE_URL`, `OLLAMA_TOKEN`, `VAULT_SECRET_PATH` |
| Usage report | `ANTHROPIC_ADMIN_KEY`, `ANTHROPIC_ADMIN_BASE_URL`, `GEMINI_BILLING_TABLE`, `GEMINI_BILLING_SERVICE`, `GEMINI_MONITORING_BASE_URL`, `GEMINI_BIGQUERY_BASE_URL` |
| Doc-trans, TCM | `DOCTRANS_MAX_CONCURRENCY`, `_MAX_BATCH_UNITS`, `_MAX_BATCH_CHARS`, `_PROMPT_DIR`, `_PROMPT`; `TCM_GLOSSARY_DIR` |
| Subtitle | `SUBTITLE_FFMPEG_PATH`, `_FFPROBE_PATH`, `_WHISPER_CLI_PATH`, `_WHISPER_THREADS`, `_TIMEOUT_MINUTES` |
| Finance, todo, history | `FINANCE_STORAGE_DIR`, `_INBOX_DIR`, `_APPLE_MAIL_ROOT`; `TODO_INBOX_NOTE`, `_INBOX_HEADING`, `_EXCLUDES`, `_GLOBAL_FILTER`; `AI_HISTORY_EXCLUDES`, `_CLAUDE_DIR`, `_CODEX_DIR`, `_VSCODE_DIR`, `_COPILOT_DIR` |
| Web | `PRICE_COMPARE_CONFIG`, `CROSSREF_MAILTO`, `CRAWLER_MAX_URLS`, `WEBDRIVER_CHROME_DRIVER_PATH`, `_CHROME_BINARY_PATH`, `_CHROME_PROFILE_ROOT_DIR`, `WEBDRIVER_POOL_MAX_TOTAL`, `_MAX_IDLE`, `_MIN_IDLE`, `_MAX_WAIT_SECONDS`, `_TEST_ON_BORROW`, `_PROFILE_PREFIX`, `_HEADLESS` |
| Obsidian | `OBSIDIAN_CLI_PATH`, `_VAULT`, `_TIMEOUT_SECONDS`, `_TEMPLATES_FOLDER`, `_REPORTS_FOLDER`, `_AUTHOR` |
| Embedding | `EMBEDDING_BASE_URL`, `_PROVIDER`, `_DIMENSIONS`, `_MODEL`; `VECTOR_STORE_TYPE`; `CHROMA_BASE_URL`, `_TENANT`, `_DATABASE`, `_COLLECTION` |
| AWS | `AWS_SDK_ENABLE_METRICS` |

Không đưa vào: biến chuẩn của vendor hay nền tảng mà tuỳ chọn (`AWS_*` còn lại, `GOOGLE_*`, `VAULT_ADDR`, `VAULT_TOKEN`, `VAULT_NAMESPACE`, `LOG4J_*`, `HOME`, `*_BASE_URL` của vendor), cờ live test, biến của script (`ENV_FILE`, `BIN_DIR`), và tên cũ bị code từ chối (`CLAUDE_CLI_EFFORT`, `TCM_CLAUDE_SKILL_EFFORT`, `TCM_LLM_<STEP>` không hậu tố). `GOOGLE_CLOUD_PROJECT`, `VAULT_ADDR`, `VAULT_TOKEN` được ghi chú trong comment.

Đề xuất đã duyệt (2026-12-30): hiểu hai tiêu chí như hai phần ở trên; biến tuỳ chọn nằm trong `.env.example` dạng comment; `DB_*` và `TESSDATA_PATH` ở Phần 1; mỗi AI key một dòng; plan trim giữ `Done` kèm ghi chú; không làm script kiểm tra drift.

## Các bước

### Phase 1: cập nhật file mẫu và tài liệu

Slot `java-workspace-2`, branch `refactor/env-example-groups`.

1. Viết lại `.env.example` theo hai phần.
   > **Comment (2026-12-30, from Phase 1):** đã đối chiếu với code, 147 tên trong file đều có nơi đọc và không thiếu biến nào do project đặt tên. Các điểm lệch so với bảng ở "Hướng làm":
   >
   > - Chỉ `anthropic`, `claude-cli`, `deepseek`, `google-genai`, `ollama`, `ollama-openai` có model trong `LlmModel`. `LlmSettings` từ chối các provider còn lại, nên `OPENAI_API_KEY`, `HF_TOKEN`, `MISTRAL_AI_API_KEY`, `GROQ_API_KEY`, `OPENROUTER_API_KEY`, `TOGETHER_API_KEY`, `NVIDIA_API_KEY`, `PERPLEXITY_API_KEY`, `XAI_API_KEY`, `LLM_BASE_URL` (và `LLM_API_KEY`, `LM_STUDIO_*`, `VLLM_*`) chỉ tới được qua `LlmClientProperties.fromEnv(provider, model)`, không app nào chọn được. Vẫn giữ trong file, kèm comment ghi rõ.
   > - `_PROVIDER`/`_MODEL` của `SUBTITLE_LLM`, `PRICE_COMPARE_LLM`, `TCM_LLM_DEFAULT` nằm ở Phần 1; `_EFFORT`/`_TEMPERATURE` của chúng ở Phần 2 (không lặp tên).
   > - Biến không có default cố định trong code, hoặc default phụ thuộc home folder, OS, provider hay định dạng tài liệu (`WEBDRIVER_CHROME_*`, `AI_HISTORY_*_DIR`, `FINANCE_APPLE_MAIL_ROOT`, `DOCTRANS_MAX_*`), để `#NAME=` rỗng và mô tả bằng comment. Nhờ vậy bỏ comment không tạo giá trị sai khi `source` hay khi `run.cmd` đọc.
2. `docs/guides/configuration.md`: bổ sung prefix còn thiếu, sửa câu mô tả nội dung `.env.example`.
3. Sửa các câu "chỉ liệt kê biến phải điền" ở `README.md`, `docs/README.md`, `docs/guides/add-llm-provider.md`, `docs/guides/add-usage-provider.md`, `docs/sdlc/`, README `java-ai`, skill `add-llm-provider`.
4. Đồng bộ comment đầu file `llm.properties.example` của Dev Desk; ghi chú ở plan trim và index.

### Phase 2 (tuỳ chọn): script kiểm tra drift

> **Comment (2026-12-30, from Phase 1):** không thực hiện theo đề xuất đã duyệt.

Branch `feat/env-example-check` từ Phase 1: mọi tên trong `.env.example` phải có nơi đọc trong code, và ngược lại trừ danh sách loại trừ.

## Verification

```bash
bash -n .env.example && env -i bash -c 'set -a; source ./.env.example; set +a; echo ok'
tools/build-jar.sh tool-dev-desk-app
ENV_FILE=.env.example DEV_DESK_PORT=8082 tools/run-jar.sh tool-dev-desk-app
```

Thêm: mỗi tên trong file tìm được nơi đọc trong code; `tools/package/package-app.sh` vẫn thay được dòng `#DEV_DESK_PLUGINS_DIR=`; link Markdown còn đúng.

## Kết quả

Phase 1 xong ngày 2026-12-30 trên branch `refactor/env-example-groups` (PR #53); Phase 2 không làm.

Đã kiểm chứng:

- `bash -n` và `source` file với `env -i`: đạt. 147 tên, không trùng, không giá trị nào chứa khoảng trắng, `<`, `>`, `$` ngoài `#GEMINI_BILLING_SERVICE="Gemini API"` (có dấu nháy, `source` và `run.cmd` đều bỏ nháy).
- Mỗi tên đều có nơi đọc trong `src/main` (literal hoặc ghép từ prefix), kiểm bằng script tạm, không commit.
- `tools/build-jar.sh tool-dev-desk-app`: BUILD SUCCESS. Dev Desk chạy với `ENV_FILE=.env.example` ở port 8082 trả `200`; khi trỏ `DEV_DESK_PLUGINS_DIR` tới `tools/bin/plugins` thì load đủ 11 plugin, không có `ERROR`.
- Đoạn `sed` của `tools/package/package-app.sh` thay được `#DEV_DESK_PLUGINS_DIR=` và `#DEV_DESK_DATA_DIR=` (thử trên bản sao, không đóng gói thật).
- Link Markdown trong các file đã sửa còn đúng; `mvn fmt:format` không đổi file nào.

Lệch so với lệnh ở "Verification": jar phải gọi là `tool-dev-desk-app-1.0-SNAPSHOT`; build đặt thêm `ENV_FILE=.env.example` để không đọc `dev.env`.

Chưa kiểm chứng: `run.cmd` trên Windows (chỉ đọc code), đóng gói portable thật, và việc biến rỗng ghi đè default của Spring.
