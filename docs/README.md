# Docs kỹ thuật java-workspace

> Trạng thái: Active · Cập nhật: 2026-12-30 · Module: toàn workspace

`docs/` là nơi giữ kiến trúc, luồng xử lý, quy ước, hướng dẫn mở rộng và lý do thiết kế. README trong từng module vẫn là entry ngắn bằng tiếng Anh (mục đích, cách chạy, bảng class). Docs ở đây viết bằng tiếng Việt, giữ nguyên identifier, path và thuật ngữ kỹ thuật.

## Đọc theo mục đích

| Muốn biết | Đọc |
| --- | --- |
| Các module nối với nhau thế nào | [architecture/overview.md](architecture/overview.md) |
| Phiên bản JDK, framework, thư viện, công cụ build | [architecture/tech-stack.md](architecture/tech-stack.md) |
| Biến môi trường nằm ở đâu, ai đọc, mặc định ở đâu | [guides/configuration.md](guides/configuration.md) |
| Quy ước code và đặt tên | [guides/conventions.md](guides/conventions.md) |
| Chạy test, test nào cần key thật | [guides/testing.md](guides/testing.md) |
| Vòng đời phát triển (SDLC) theo loại project | [sdlc/README.md](sdlc/README.md) |
| Thêm một plugin vào Dev Desk | [guides/add-dev-desk-plugin.md](guides/add-dev-desk-plugin.md) |
| Thêm một LLM provider vào `java-ai` | [guides/add-llm-provider.md](guides/add-llm-provider.md) |
| Thêm một provider đọc usage/cost | [guides/add-usage-provider.md](guides/add-usage-provider.md) |
| Plugin runtime, classloader, pipeline của Dev Desk | [subsystems/dev-desk.md](subsystems/dev-desk.md) |
| Cách `java-ai` dựng và dùng ChatModel | [subsystems/java-ai.md](subsystems/java-ai.md) |
| Luồng dịch văn bản và tài liệu | [subsystems/document-translation.md](subsystems/document-translation.md) |
| Vì sao thiết kế như vậy | [decisions/README.md](decisions/README.md) |
| Plan đã/đang làm | [plans/README.md](plans/README.md) |

## Một nguồn sự thật cho mỗi loại thông tin

Mỗi loại thông tin chỉ được mô tả đầy đủ ở một file. Nơi khác chỉ link, không chép lại. Khi hai nơi lệch nhau, file sở hữu là bản đúng.

| Loại thông tin | File sở hữu |
| --- | --- |
| Lệnh build/run jar, đóng gói portable | [tools/README.md](../tools/README.md) |
| Biến môi trường và default của một app | README của module app, ví dụ [tool-dev-desk-app](../modules/tool/tool-dev-desk/tool-dev-desk-app/README.md#configuration) |
| Biến môi trường của provider LLM | README [java-ai](../modules/java/java-infra/java-composite/java-ai/README.md) và `LlmProvider` trong code |
| Danh sách biến môi trường | `.env.example` ở root (không có giá trị thật): biến phải điền và, dạng comment, biến tuỳ chọn do project đặt tên; mô tả ở README module, xem [guides/configuration.md](guides/configuration.md) |
| Bảng class/package của module | README của module đó |
| Workflow chi tiết của tcm-book-trans | [tool-doc-trans-tcm-core/README.md](../modules/tool/tool-core/tool-doc-trans-tcm-core/README.md) |
| Kiến trúc, luồng xử lý, how-to mở rộng | `docs/` |
| Pha, Definition of Done và khác biệt vòng đời theo loại project | [sdlc/](sdlc/README.md) |
| Lý do thiết kế | [decisions/](decisions/README.md) |

## Quy ước cho file trong `docs/`

- Mỗi file có một dòng header ngay dưới tiêu đề: `> Trạng thái: Active | Draft | Superseded · Cập nhật: YYYY-MM-DD · Module: ...`.
- Tên class, path, biến môi trường đặt trong backtick và phải tồn tại thật trong repo. Đổi tên hoặc xóa class thì sửa doc nhắc tới nó.
- Không ghi giá trị secret. Chỉ ghi tên biến.
- Không chép lại bảng class hay bảng biến đã có ở file sở hữu; link tới nó.
- ADR chỉ ghi lý do đã có nguồn (commit, README, comment trong code). Không suy đoán lý do.
- File mới bắt đầu từ [templates/](templates/).

## Kiểm tra docs

Hai kiểm tra nên chạy sau mỗi lần sửa docs:

1. Mọi link tương đối trong `docs/` và README đã sửa phải resolve được.
2. Mọi class hoặc path được nhắc phải tồn tại (`git grep -l "class Name"`, `test -e path`).
