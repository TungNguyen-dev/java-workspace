# SDLC: Plugin Dev Desk

> Trạng thái: Active · Cập nhật: 2026-12-25 · Module: `modules/tool/tool-dev-desk/tool-dev-desk-plugins`

## Phạm vi

Mỗi `plugin-<tên>` là một zip nạp lúc runtime bởi pf4j; mỗi `ToolExtension` trong đó thành một tool với giao diện dựng từ `params()`. Hiện có: `plugin-ai-usage`, `plugin-base64`, `plugin-citation-check`, `plugin-crawler`, `plugin-document-converter`, `plugin-doc-trans`, `plugin-subtitle`, `plugin-tcm-book-trans`, `plugin-text-correction`. Mẫu nhỏ nhất: `plugin-base64`.

## Các pha

Phần chung: [README SDLC](README.md). Các bước code từng dòng nằm ở [../guides/add-dev-desk-plugin.md](../guides/add-dev-desk-plugin.md), không chép lại ở đây.

| Pha | Khác biệt của loại này |
| --- | --- |
| Yêu cầu | Logic nghiệp vụ nằm ở core tool ([tool-cli.md](tool-cli.md)); plugin chỉ là lớp bọc để có giao diện web. Nếu chưa có core thì làm core trước |
| Thiết kế | Chọn `layout` (`AUTO`, `FORM`, `TRANSFORM`, `FILE`, `TABLE`) và danh sách `ParamSpec`. Tool có tham số `file` dùng được làm bước pipeline: [../subsystems/dev-desk.md](../subsystems/dev-desk.md#pipeline) |
| Code | Chỉ phụ thuộc `tool-dev-desk-api` (scope `provided`) và core tool của nó, không phụ thuộc `tool-dev-desk-core`. `plugin.id` là `<tên>`. Bọc phần thực thi bằng `PluginClassLoaderUtils.withPluginClassLoader` khi dùng `ServiceLoader`, xem [ADR 0004](../decisions/0004-plugin-classloader-rules.md). Tool thử nghiệm gắn `@Experimental` |
| Test | Tiêm phụ thuộc qua constructor package-private để test không cần mạng. Sau đó nạp zip vào app thật và chạy tool trên giao diện, vì lỗi classloader chỉ lộ ra khi chạy trong pf4j |
| Build/đóng gói | `mvn -f modules/tool/tool-dev-desk/pom.xml clean package -DskipTests` ghi zip vào `modules/tool/tool-dev-desk/dist/plugins`. Core tool và phụ thuộc của nó được đóng vào `lib/` của zip qua `src/main/assembly/plugin.xml` |
| Release/triển khai | Copy zip vào thư mục `DEV_DESK_PLUGINS_DIR` (thường `tools/bin/plugins`); với `DEV_DESK_WATCH=true` app tự nạp lại. Lệnh: [tools/README.md](../../tools/README.md#run-dev-desk). Muốn plugin có trong bản portable thì thêm module vào `BUILD_MODULES` của `tools/package/profiles/dev-desk.conf` |
| Vận hành/bảo trì | `DEV_DESK_ALLOWED_PLUGINS` giới hạn plugin được nạp (rỗng là cho phép tất cả). Mỗi plugin có thư mục dữ liệu riêng qua `ToolContext.dataDir()`. Cấu hình LLM chung qua `llm.properties` ở data root |
| Ngừng dùng | Gỡ `<module>` khỏi `modules/tool/tool-dev-desk/pom.xml`, xóa zip khỏi `dist/plugins` và `tools/bin/plugins`, gỡ dòng ở bảng Plugins trong [README Dev Desk](../../modules/tool/tool-dev-desk/README.md#plugins) và khỏi lệnh `mvn -pl` trong `tools/README.md`. Pipeline JSON dùng `toolId` của plugin đó phải sửa hoặc xóa |

## Definition of Done riêng

- [ ] `plugin.properties` đủ `plugin.id`, `plugin.class`, `plugin.version`, `plugin.provider`, `plugin.description`.
- [ ] Zip nạp được vào app đang chạy, tool xuất hiện và chạy đúng, không `NoClassDefFoundError`.
- [ ] Module đã đăng ký trong `modules/tool/tool-dev-desk/pom.xml` trước `tool-dev-desk-app`.
- [ ] Có dòng trong bảng Plugins của [README Dev Desk](../../modules/tool/tool-dev-desk/README.md#plugins) và README ngắn của plugin.
- [ ] Tool lỗi do người dùng ném `ToolException`; kết quả một phần trả `ToolResult.incomplete`.

## Xem thêm

- [../subsystems/dev-desk.md](../subsystems/dev-desk.md): plugin runtime, classloader, pipeline
- [spring-boot-app.md](spring-boot-app.md): app chứa plugin
