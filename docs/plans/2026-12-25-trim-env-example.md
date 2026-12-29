# Plan: Thu gọn `.env.example`

> Trạng thái: Done · Cập nhật: 2026-12-25 · Module: `.env.example`, `docs/`, README các module

> **Comment (2026-12-30, from env-example-inventory):** quyết định "không đưa biến tuỳ chọn vào, kể cả dạng comment" đã được thay bởi [2026-12-29-env-example-inventory.md](2026-12-29-env-example-inventory.md). Plan này giữ trạng thái `Done`.

## Context

`.env.example` có khoảng 140 biến, phần lớn đã có default trong code hoặc SDK (URL, timeout, pool, model embedding…). Người dùng muốn file chỉ còn **biến phải điền**. Không đổi code Java; `dev.env` hiện có vẫn chạy như cũ.

## Hướng làm

Giữ biến nếu là secret, là giá trị bắt buộc không có default, hoặc là LLM mặc định của Dev Desk. Còn lại bỏ, kể cả dạng comment.

| Nhóm | Biến giữ lại (18) |
| --- | --- |
| Database, OCR | `DB_URL`, `DB_USER`, `DB_PASS`, `TESSDATA_PATH` |
| AI key | `ANTHROPIC_API_KEY`, `ANTHROPIC_ADMIN_KEY` (chỉ cho usage report), `OPENAI_API_KEY`, `GEMINI_API_KEY`, `DEEPSEEK_API_KEY`, `HF_TOKEN` |
| LLM mặc định | `DEV_DESK_DEFAULT_PROVIDER=deepseek`, `DEV_DESK_DEFAULT_MODEL=deepseek-v4-flash` |
| Tools | `DEV_DESK_PASSWORD`, `FINANCE_IMAP_HOST`, `FINANCE_IMAP_USER`, `FINANCE_IMAP_PASSWORD`, `TODO_VAULT_DIR`, `SUBTITLE_WHISPER_MODEL` |

Đầu file ghi: biến tuỳ chọn và default xem ở `docs/guides/configuration.md`; provider khác dùng `<PREFIX>_API_KEY`; `claude-cli` và Ollama không cần key.

Thay đổi đối với người copy file mới (không ảnh hưởng `dev.env` đang dùng):

- `TCM_LLM_*` bị bỏ: CLI TCM dùng `DEV_DESK_DEFAULT_*` cho mọi step, không còn tự trộn `claude-cli` và Gemini.
- Note của todo về default `Inbox.md` thay vì `Daily/{yyyy-MM-dd}.md`; Obsidian dùng vault đang mở.
- `AWS_SDK_ENABLE_METRICS` về default `false` (file cũ đặt `true`).

## Các bước

### Phase 1: Chuyển tài liệu biến vào README

1. Với mỗi biến bị bỏ, README hoặc doc của module sở hữu ghi tên và default, default lấy từ code.
2. Sửa `docs/guides/configuration.md`: `.env.example` chỉ liệt kê biến phải điền.
3. Sửa các chỗ nói `.env.example` là danh sách đầy đủ.

### Phase 2: Viết lại file mẫu

1. Viết lại `.env.example` theo bảng trên.
2. Thu gọn `tool-dev-desk-app/llm.properties.example` theo cùng tiêu chí.
3. Lưu plan và thêm vào `docs/plans/README.md`.
4. Commit, mở PR vào `master`, merge.

## Verification

- Mọi biến bị bỏ còn được ghi trong ít nhất một README hoặc doc (tên đầy đủ hoặc theo mẫu như `TCM_LLM_<STEP>_*`).
- Mọi biến giữ lại có nơi đọc trong code.
- `tools/package/package-app.sh` vẫn dùng được: `ENV_DEFAULTS` thêm key vào `app.env` khi template không có.
- Chạy Dev Desk từ jar chỉ với các biến trong file mới (`DEV_DESK_PORT` tạm): app khởi động, form có LLM mặc định `deepseek`.
- Kiểm tra link tương đối trong các file Markdown đã sửa. Không đọc `dev.env`.

## Kết quả

- `.env.example` còn 18 biến; `llm.properties.example` còn LLM mặc định và 6 key AI.
- Tài liệu biến bổ sung trong README của `java-ai`, `java-embedding`, `java-selenium`, `java-aws`, `java-obsidian`, `java-logging`, `tool-finance-sync-core`, `tool-dev-desk-app`, `plugin-doc-trans`, `plugin-crawler`.
- Đã kiểm tra: `mvn fmt:format` không đổi file nào; build `tool-dev-desk-app` và các plugin với `-am -DskipTests` pass; chạy jar chỉ với biến trong file mới, form `doc-trans`, `tcm-book-trans`, `text-correct`, `subtitle`, `llm-chat` mặc định `deepseek` / `deepseek-v4-flash`.
- Chưa chạy: `package-app.sh` (chỉ đọc code), unit test (không đổi code Java), lời gọi LLM thật.
