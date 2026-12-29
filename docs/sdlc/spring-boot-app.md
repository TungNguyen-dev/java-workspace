# SDLC: Ứng dụng Spring Boot

> Trạng thái: Active · Cập nhật: 2026-12-30 · Module: `modules/tool/tool-dev-desk`

## Phạm vi

Ứng dụng chạy thật, dùng hằng ngày: Dev Desk, gồm `tool-dev-desk-api` (hợp đồng plugin), `tool-dev-desk-core` (nạp plugin, `ToolRegistry`, pipeline), `tool-dev-desk-mcp` (cầu nối MCP server) và `tool-dev-desk-app` (web UI Spring MVC + Thymeleaf). Khác demo Spring ở chỗ có cấu hình, dữ liệu và plugin thật cần giữ qua các lần nâng cấp.

## Các pha

Phần chung: [README SDLC](README.md).

| Pha | Khác biệt của loại này |
| --- | --- |
| Yêu cầu | Phân biệt thay đổi ở hợp đồng plugin (`-api`, ảnh hưởng mọi plugin), ở runtime (`-core`), ở MCP server (`-mcp`) hay ở giao diện (`-app`) |
| Thiết kế | Đổi `-api` là đổi hợp đồng: plugin đã build có thể hỏng, nên ghi plan và cân nhắc ADR. Thiết kế hiện tại: [../subsystems/dev-desk.md](../subsystems/dev-desk.md) |
| Code | Cấu hình đọc qua placeholder trong `application.yaml` (`${DEV_DESK_PORT:8080}`) vào `HubProperties` (prefix `hub`). Module Spring Boot kế thừa root phải khai báo lại `java-logging` với `<optional>false</optional>`, xem [ADR 0003](../decisions/0003-logging-resource-only.md). Version Spring AI và Jackson có bản riêng ở `modules/tool/tool-dev-desk/pom.xml` |
| Test | `mvn -pl modules/tool/tool-dev-desk/tool-dev-desk-app -am test`. Sau đó chạy app thật với bộ plugin mặc định và mở http://127.0.0.1:8080 để kiểm tra các tool chính |
| Build/đóng gói | Executable jar `tool-dev-desk-app-1.0-SNAPSHOT.jar` cùng zip plugin; lệnh đầy đủ ở [tools/README.md](../../tools/README.md#run-dev-desk). Bản portable có JRE kèm theo: `tools/package/package-app.sh --profile dev-desk` (chạy trên đúng OS và CPU đích, jpackage không build chéo) |
| Release/triển khai | Copy jar và plugin vào `tools/bin/`, chạy bằng `tools/run-jar.sh`. `DEV_DESK_PLUGINS_DIR` và `DEV_DESK_DATA_DIR` đặt là đường dẫn tuyệt đối. Bản portable dùng `plugins` và `data` cạnh app theo `ENV_DEFAULTS` của profile |
| Vận hành/bảo trì | Biến `DEV_DESK_*`: [README tool-dev-desk-app](../../modules/tool/tool-dev-desk/tool-dev-desk-app/README.md#configuration). Nâng cấp plugin bằng cách copy zip mới, `DEV_DESK_WATCH=true` để hot reload. Dữ liệu plugin và pipeline nằm trong `DEV_DESK_DATA_DIR`, giữ lại khi nâng cấp app |
| Ngừng dùng | Tool bị bỏ thì gỡ plugin ([dev-desk-plugin.md](dev-desk-plugin.md)). Bỏ cả app thì gỡ module, `tools/package/profiles/dev-desk.conf`, cập nhật README gốc và overview |

## Definition of Done riêng

- [ ] App khởi động với bộ plugin mặc định và các tool chính chạy được.
- [ ] Đổi `-api` thì mọi plugin trong `tool-dev-desk-plugins` vẫn build được: `mvn -f modules/tool/tool-dev-desk/pom.xml clean package -DskipTests`.
- [ ] Biến `DEV_DESK_*` mới có trong `application.yaml`, README `tool-dev-desk-app`; và trong `.env.example` (dạng comment nếu tuỳ chọn).
- [ ] Bản portable (nếu phát hành) khởi động được từ thư mục sạch.
- [ ] Executable jar còn ghi log (backend Log4j2 không bị loại khỏi jar).

## Xem thêm

- [../architecture/tech-stack.md](../architecture/tech-stack.md)
- [README tool-dev-desk](../../modules/tool/tool-dev-desk/README.md)
