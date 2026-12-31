# Vòng đời phát triển (SDLC)

> Trạng thái: Active · Cập nhật: 2026-12-31 · Module: toàn workspace

Repo là một multi-module Maven nhưng các module không có cùng vòng đời: thư viện chỉ cần `mvn install`, tool CLI đóng thành jar chạy được, plugin Dev Desk đóng thành zip, demo Spring không có release. File này giữ khung 8 pha và Definition of Done chung; mỗi loại project chỉ ghi phần khác biệt ở file riêng.

## Module của tôi thuộc loại nào

| Loại | Module | File |
| --- | --- | --- |
| Thư viện | `java-core/*`, `java-sample/*`, `java-infra/*`, `java-logging`, `java-testing` | [library.md](library.md) |
| Tool CLI | `tool-core/tool-*-core`, `tool-doc-trans-tcm-core` | [tool-cli.md](tool-cli.md) |
| Plugin Dev Desk | `tool-dev-desk/tool-dev-desk-plugins/plugin-*` | [dev-desk-plugin.md](dev-desk-plugin.md) |
| Ứng dụng Spring Boot | `tool-dev-desk/tool-dev-desk-app` (cùng `-api`, `-core`, `-mcp`) | [spring-boot-app.md](spring-boot-app.md) |
| Demo Spring | `modules/spring/spring-core`, `modules/spring/spring-boot`, `modules/spring/spring-projects` | [spring-demo.md](spring-demo.md) |
| Benchmark | `java-benchmark` | [benchmark.md](benchmark.md) |

Loại mới: bắt đầu từ [../templates/sdlc.md](../templates/sdlc.md).

## Tám pha

```mermaid
flowchart LR
    req[Yêu cầu] --> design[Thiết kế] --> code[Code] --> test[Test] --> build[Build/đóng gói] --> rel[Release/triển khai] --> ops[Vận hành/bảo trì] --> retire[Ngừng dùng]
    test -. lỗi .-> code
    ops -. thay đổi mới .-> req
```

| Pha | Đầu vào | Đầu ra trong repo |
| --- | --- | --- |
| Yêu cầu | Nhu cầu, vấn đề cần giải | Mục tiêu và phạm vi, ghi ở phần Context của plan |
| Thiết kế | Yêu cầu | Plan trong [../plans/](../plans/README.md) (template [../templates/plan.md](../templates/plan.md)); ADR trong [../decisions/](../decisions/README.md) khi chọn giữa các hướng và cần giữ lý do |
| Code | Plan đã chốt | Code theo [../guides/conventions.md](../guides/conventions.md); module mới đăng ký trong pom cha |
| Test | Code | `*Test` pass không cần mạng/key; `*LiveIT` cho phần cần dịch vụ thật, xem [../guides/testing.md](../guides/testing.md) |
| Build/đóng gói | Code đã test | Artifact của loại project (jar, shaded jar, zip, thư mục portable) |
| Release/triển khai | Artifact | Đưa artifact tới nơi chạy; chi tiết khác nhau theo loại |
| Vận hành/bảo trì | Bản đang chạy | Cấu hình ở [../guides/configuration.md](../guides/configuration.md), nâng phiên bản, sửa lỗi |
| Ngừng dùng | Quyết định gỡ | Gỡ module khỏi pom cha, cập nhật docs, đổi trạng thái plan/ADR |

Repo hiện không có pipeline CI; pha test và build là lệnh Maven chạy cục bộ trước khi merge.

## Definition of Done chung

- [ ] Plan (nếu có) đổi sang `Done` và điền phần Kết quả; bảng ở [../plans/README.md](../plans/README.md) khớp.
- [ ] Code tuân thủ [../guides/conventions.md](../guides/conventions.md), đã chạy `mvn fmt:format`.
- [ ] `mvn -pl <module> -am verify` pass.
- [ ] Không secret trong code, test, docs; biến mới ghi ở README module sở hữu; biến phải điền và biến tuỳ chọn do project đặt tên còn có trong `.env.example`.
- [ ] README của module cập nhật (mục đích, cách chạy, bảng class).
- [ ] Thêm hoặc đổi phụ thuộc giữa các module thì cập nhật [../architecture/overview.md](../architecture/overview.md).
- [ ] Commit theo Conventional Commits (`feat(ai): ...`, `build: ...`).
- [ ] Link tương đối và class/path nhắc trong docs vẫn tồn tại (hai kiểm tra ở [../README.md](../README.md#kiểm-tra-docs)).

## Xem thêm

- [../architecture/overview.md](../architecture/overview.md): các tầng và phụ thuộc giữa module
- [../../tools/README.md](../../tools/README.md): lệnh build, chạy, đóng gói
