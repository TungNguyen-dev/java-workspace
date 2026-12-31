# Quy ước code và đặt tên

> Trạng thái: Active · Cập nhật: 2026-12-31 · Module: toàn workspace

Đây là các quy ước của repo, đúc kết từ code hiện có và cấu hình build. Phần lớn code mới tuân theo chúng, nhưng code cũ có thể lệch; khi sửa code cũ không cần dọn hàng loạt.

## Code

- Không viết Javadoc (`/** ... */`, `@param`, `@return`) và không viết comment đầu class, method, field. Tên và kiểu mang ý nghĩa. Ngoại lệ: `package-info.java` và `module-info.java`.
- Comment `//` trong thân method chỉ cho logic quan trọng: lý do không hiển nhiên, ràng buộc, workaround, đánh đổi. Không kể lại điều code đã nói.
- Không thêm hay xóa comment trong code có sẵn khi sửa, trừ khi được yêu cầu.
- Comment và message (exception, log, console, validation, UI) viết bằng tiếng Anh. Tiếng Việt chỉ nằm trong dữ liệu mà code xử lý: regex, tiêu đề tài liệu cần khớp, prompt, fixture test.
- Class tiện ích đặt tên kết thúc bằng `Utils` (`StringUtils`, `ChatModelUtils`), không dùng `Util`, `Helper`, `Utility`. Class tiện ích thường là `final` với constructor private ném `UnsupportedOperationException` (như `ChatModelUtils`), nhưng không phải file `*Utils.java` nào cũng làm vậy. Trong `java-foundation`, mỗi chủ đề là một package ngay dưới package gốc (`collection`, `io`, `net`, ...), không tạo package con `utils`.
- CLI mới parse args bằng `tungnn.tutor.java.foundation.cli.ArgsUtils`, không tự viết vòng lặp; các option LLM đọc bằng `LlmOptions.from`.
- Model dữ liệu ưu tiên `record` bất biến (ví dụ `HubProperties`, `ToolResult`, `UsageSnapshot`).

## Định dạng

- Code được format bằng `fmt-maven-plugin` với `open-java-format`. Chạy `mvn fmt:format` trước khi commit nếu IDE chưa tự format.

## Đặt tên

| Loại | Quy ước | Ví dụ |
| --- | --- | --- |
| Package root | `tungnn.tutor.java.<khu vực>` | `tungnn.tutor.java.ai`, `tungnn.tutor.java.tool.hub` |
| Core của tool | module `tool-<tên>-core` trong `tool-core`: một việc, tái sử dụng được | `tool-text-correction-core` |
| Workflow | module `tool-<tên>-workflow` trong `tool-core`: ghép nhiều core thành quy trình nhiều bước có tri thức miền | (chưa có module nào) |
| Ứng dụng | module `tool-<tên>` chứa `tool-<tên>-app` | `tool-dev-desk/tool-dev-desk-app` |
| Plugin Dev Desk | module `plugin-<tên>`, `plugin.id` là `<tên>` | `plugin-base64` có id `base64` |
| Thư viện bao quanh bên thứ ba | `java-<tên>` trong `java-infra` | `java-selenium` |
| Test | `<Class>Test` cho unit test; `<Name>LiveIT` cho test gọi dịch vụ thật | `UsageProviderLiveIT` |
| Provider LLM | enum `LlmProvider` viết hoa `SNAKE_CASE`; tên CLI/cấu hình là `kebab-case` (`LlmProvider.cliName()`) | `HUGGING_FACE` ↔ `hugging-face` |

## Module và phụ thuộc

- Mỗi phụ thuộc nội bộ phải đi xuống một lớp thấp hơn, không đi ngang và không nhảy nhóm; `workspace-rules` kiểm tra, quy tắc ở [../architecture/overview.md](../architecture/overview.md#quy-tắc-phân-lớp).
- Plugin Dev Desk chỉ phụ thuộc `tool-dev-desk-api` (scope `provided`) và module của `tool-core`. Không phụ thuộc `tool-dev-desk-core`.
- Version của Spring Boot, Spring AI, Jackson (2 và 3) và MCP SDK chỉ khai báo ở `modules/java/java-base/java-base-starter/pom.xml`, không lặp ở module khác. Các pom trong `modules/spring` kế thừa `spring-boot-starter-parent` nên không đọc được: khi nâng phiên bản phải sửa cả version parent ở `modules/spring/spring-core/pom.xml` và `spring-ai.version` ở `modules/spring/spring-ai-agent/pom.xml`. MCP SDK không nằm trong BOM được import, nên khi nâng `spring-ai.version` phải nâng cùng `mcp-sdk.version`.
- Thêm phụ thuộc giữa các module thì cập nhật [../architecture/overview.md](../architecture/overview.md).

## Git

- Commit theo kiểu Conventional Commits như lịch sử hiện có: `feat(ai): ...`, `build: ...`, `refactor(logging): ...`.
