# SDLC: Tool CLI

> Trạng thái: Active · Cập nhật: 2026-12-30 · Module: `modules/tool/tool-core`

## Phạm vi

Module trong `tool-core` chạy như một dòng lệnh: `tool-todo-core`, `tool-ai-usage-core`, `tool-ai-history-core`, `tool-finance-sync-core`, `tool-citation-check-core`, `tool-doc-trans-tcm-core`, `tool-db-schema-core`. Hai dạng: `-core` làm một việc và tái sử dụng được; `-workflow` ghép nhiều core thành quy trình nhiều bước có tri thức miền. Một số core (`tool-doc-trans-core`, `tool-text-correction-core`, `tool-crawler-core`) chỉ là thư viện cho tool khác và Dev Desk, không có jar chạy riêng.

## Các pha

Phần chung: [README SDLC](README.md).

| Pha | Khác biệt của loại này |
| --- | --- |
| Yêu cầu | Xác định đây là `-core` (một việc) hay `-workflow` (ghép core). Workflow phải nêu rõ các bước và chỗ cần con người duyệt |
| Thiết kế | Đặt tên `tool-<tên>-core` hoặc `tool-<tên>-workflow`. Gọi LLM thì đi qua `java-ai` ([../subsystems/java-ai.md](../subsystems/java-ai.md)), không gọi SDK trực tiếp. Quy trình dịch: [../subsystems/document-translation.md](../subsystems/document-translation.md) |
| Code | Có class `main` và cấu hình `maven-shade-plugin` (`shadedClassifierName` là `all`, `ManifestResourceTransformer` với `mainClass`, `ServicesResourceTransformer`) như `tool-todo-core/pom.xml`. Tùy chọn CLI và biến môi trường đọc ở một nơi, ghi vào README module |
| Test | `*Test` không cần key; bước gọi LLM hoặc dịch vụ ngoài dùng stub hoặc client giả (ví dụ `TcmTranslationServiceTest`). Chạy thật với dữ liệu thật là việc thủ công, kết quả nằm ngoài repo |
| Build/đóng gói | `mvn -pl modules/tool/tool-core/<module> -am clean package -DskipTests` tạo `<module>-<version>-all.jar`. Dùng jar `-all`, không dùng jar thường |
| Release/triển khai | Copy jar `-all` vào `tools/bin/` rồi `tools/run-jar.sh <tên-jar> [args]`. Muốn chạy không cần JDK thì đóng portable bằng `tools/package/package-app.sh` với profile trong `tools/package/profiles/` (hiện có `tcm-book-trans`). Lệnh chi tiết: [tools/README.md](../../tools/README.md) |
| Vận hành/bảo trì | Key và cấu hình nằm trong `dev.env` (không commit), `run-jar.sh` nạp file này; `.env.example` liệt kê biến phải điền và biến tuỳ chọn do project đặt tên, mô tả ở README module. Dữ liệu vào/ra cục bộ ở `storage/`. Run dài dùng `caffeinate` đã có sẵn trong `run-jar.sh` |
| Ngừng dùng | Gỡ module khỏi `modules/tool/tool-core/pom.xml`, gỡ profile ở `tools/package/profiles/`, cập nhật bảng Applications ở README gốc và [overview](../architecture/overview.md) |

## Definition of Done riêng

- [ ] Jar `-all` build được và chạy được qua `tools/run-jar.sh` với một đầu vào mẫu.
- [ ] README module có bảng tùy chọn CLI, bảng biến môi trường với default và lệnh chạy.
- [ ] Thiếu key hoặc đầu vào sai thì báo lỗi rõ ràng, không treo.
- [ ] Biến mới ghi ở README module; có trong `.env.example` (biến tuỳ chọn dạng comment), không có giá trị thật.
- [ ] Nếu tool cũng chạy trong Dev Desk, đã có plugin tương ứng ([dev-desk-plugin.md](dev-desk-plugin.md)).

## Xem thêm

- [tools/README.md](../../tools/README.md): build, chạy, đóng gói portable
- [README tool-core](../../modules/tool/tool-core/README.md)
- [../guides/configuration.md](../guides/configuration.md)
