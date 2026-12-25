# Plan: Tách module `tool-dev-desk-mcp`

> Trạng thái: Active · Cập nhật: 2026-12-25 · Module: `modules/tool/tool-dev-desk`, `modules/tool/tool-dev-desk/tool-dev-desk-mcp`, `modules/workspace-rules`

## Context

MCP server của Dev Desk đang nằm trong gói `tungnn.tutor.java.tool.hub.app.mcp` của `tool-dev-desk-app`. Cần tách thành module riêng `tool-dev-desk-mcp`. App vẫn phục vụ `/mcp`, hành vi không đổi.

Gói `mcp` không tách thẳng được: nó dùng `job.*` và `ui.*` của app, kéo theo `RunStore` (SQLite) và `HubProperties`. Vì vậy phải chuyển phần mô hình thuần xuống `tool-dev-desk-core` trước.

## Hướng làm

| Lớp | Đích |
| --- | --- |
| `FieldView`, `FieldViewFactory`, `Widget`, `ResultView`, `ResultViewFactory` | `tool-dev-desk-core`, gói `hub.core.view` |
| `Job`, `JobStatus`, `JobTask`, `JobToolContext`, `JobService`, `JobHistory` (interface mới) | `tool-dev-desk-core`, gói `hub.core.job` |
| 6 lớp `mcp` | `tool-dev-desk-mcp`, gói `hub.mcp` |
| `RunStore` (thêm `implements JobHistory`), `HubProperties`, `ToolCatalog`, web, config | Ở lại app |

- `core` vẫn không dùng Spring: bỏ annotation trên `JobService`, `ResultViewFactory`, `McpToolBridge`; app tạo bean tường minh.
- `McpToolBridge` nhận `Predicate<String> hiddenTool` thay cho `ToolCatalog`; app truyền `catalog::isHiddenAsExperimental`.

## Các bước

### Phase 0: Cập nhật các slot

Dùng skill `slots` để fetch và sync cả 6 slot với `origin/master`. Chỉ sync slot rảnh (ở `master`, working tree sạch); slot bận thì giữ nguyên và báo lại.

### Phase 1: Chuyển mô hình job và view xuống core

Slot `java-workspace-2`, branch `refactor/dev-desk-job-view-core`, PR vào `master`.

1. Lưu plan này vào `docs/plans/2026-12-25-dev-desk-mcp-module.md`, thêm dòng vào `docs/plans/README.md`.
2. `git mv` các lớp `ui`/`job` trong bảng trên sang `core`; sửa `package` và import (kể cả `ToolController`, `ui/*`, `mcp/*`).
3. Thêm `JobHistory` với hai method `start` và `finish` theo chữ ký của `RunStore`; `JobService` nhận `JobHistory`, giữ constructor package-private nhận `Clock`.
4. Thêm `app/config/JobConfig`: bean `JobService` (`destroyMethod = "shutdown"`) và `ResultViewFactory`.
5. Test: chuyển `JobServiceTest` (dùng fake `JobHistory`) và `ResultViewTest` sang core. `ToolControllerTest`, `McpSecurityTest` đổi `@Import` sang `JobConfig`.
6. Cập nhật README và `package-info` của core, README của app, `docs/subsystems/dev-desk.md`.

### Phase 2: Tạo `tool-dev-desk-mcp`

Slot `java-workspace-3`, branch `refactor/dev-desk-mcp-module`, tách từ branch Phase 1 sau khi đã push; PR nhắm vào branch đó. Sau khi PR Phase 1 merge: rebase lên `master` (`git rebase --onto` nếu squash) và đổi base.

> **Comment (2026-12-25, from Phase 1):** `dependency:tree` của app cho thấy MCP SDK là `io.modelcontextprotocol.sdk:mcp` 2.2.0 (kéo `mcp-json-jackson3`) và `io.modelcontextprotocol.sdk:mcp-core` 2.2.0, đến qua `spring-ai-starter-mcp-server-webmvc`. Không phương thức nào ở `job`/`view` phải đổi visibility.

> **Comment (2026-12-25, from Phase 2):** `spring-ai-bom` và `spring-boot-dependencies` không quản lý version của MCP SDK. Module chỉ khai báo `mcp-core` (code không dùng trực tiếp `mcp` hay `mcp-json-jackson3`, starter ở app vẫn kéo chúng), version lấy từ property mới `mcp-sdk.version` (2.2.0) trong `tool-dev-desk/pom.xml`; khi nâng `spring-ai.version` phải nâng cả property này. `McpSecurityTest` không import lớp `mcp` nào trực tiếp nên không phải sửa `@Import`. Test hiện có không phủ việc ẩn tool `@Experimental` qua MCP.

1. Tạo `tool-dev-desk-mcp/pom.xml`; thêm module vào `tool-dev-desk/pom.xml` trước app; app phụ thuộc module mới.
   - Phụ thuộc: `tool-dev-desk-core`, `tool-dev-desk-api`, MCP SDK, `spring-context`, `spring-web`, `spring-security-core`, `jakarta.servlet-api` (`provided`).
   - Không dùng starter để tránh kéo logback (ADR 0003). `spring-ai-starter-mcp-server-webmvc` vẫn ở app.
2. `git mv` 6 lớp và 6 test; thêm `package-info.java`.
3. Đổi `McpToolBridge` như mục "Hướng làm"; giữ nguyên comment đang có.
4. Thêm `app/config/McpConfig` (bean `McpOutputStore` chuyển từ `HubConfig`, và `McpToolBridge`); `SecurityConfig` đổi import `McpOriginFilter`.
5. `McpToolBridgeTest` dùng `JobHistory` no-op và `id -> false`, không dùng lớp nào của app.
6. `workspace-rules/src/test/resources/layers.properties`: `tool-dev-desk-mcp=app,10`, `tool-dev-desk-app=app,11`.
7. Docs: `docs/architecture/overview.md` (bảng bậc và mermaid), `docs/subsystems/dev-desk.md`, `docs/sdlc/spring-boot-app.md`, README của Dev Desk, app, và README mới cho module.

Hai phase chạy tuần tự vì Phase 2 cần code của Phase 1. Mỗi phase giao cho một agent `slot-coder`.

## Rủi ro

- Tên artifact MCP SDK trong Spring AI 2.1.0 chưa được xác minh (`mcp` hay `mcp-core`, Jackson có thể tách riêng): kiểm tra bằng `mvn dependency:tree` trước khi viết pom.
- Lớp mất annotation sẽ làm hỏng `@Import` trong test: grep lại toàn bộ.
- Slot không dùng chung Maven artifact: ở `java-workspace-3` phải `mvn install` hoặc build với `-am`.

## Verification

```bash
mvn fmt:format
mvn -pl modules/tool/tool-dev-desk/tool-dev-desk-app -am verify
mvn -pl modules/workspace-rules test
mvn -pl modules/tool/tool-dev-desk/tool-dev-desk-app dependency:tree -Dincludes=ch.qos.logback   # không được có logback
grep -rn "hub\.app\.mcp" modules docs   # phải rỗng sau Phase 2
```

Smoke test (slot 3): chạy jar với `DEV_DESK_PORT=8083`, thư mục data và plugins tạm, rồi:

- `POST /mcp` `initialize` và `tools/list` trả về `dev-desk-job`.
- Request có `Origin: https://evil.example` nhận 403.
- Mở một form có `select` phụ thuộc, các option vẫn lọc đúng.

## Kết quả

Phase 1 đã merge vào `master` (PR #38). Phase 2 chờ merge ở PR #40: PR #39 đã bị merge vào branch của Phase 1 thay vì `master`, nên branch được rebase lên `master` và mở PR mới.

- `verify` của app (`-am`) và test của `workspace-rules` pass; `dependency:tree` của app không có logback; không còn `hub.app.mcp` ngoài `docs/plans`.
- Smoke test trên port 8083 với plugin build từ branch: `initialize`, `tools/list` (có `dev-desk-job` và 13 tool của plugin), gọi `base64` thành công, `Origin` lạ nhận 403, trang `llm-chat` render option map của các select phụ thuộc.
- Chưa kiểm tra: lọc option trên trình duyệt (chỉ kiểm tra HTML), MCP client thật, `tools/list_changed` khi hot reload plugin.

Sửa sau code review:

- Branch Phase 1: README của app mô tả lại gói `ui`; `docs/guides/conventions.md` ghi ngoại lệ Javadoc cho `package-info.java` và `module-info.java`.
- Ghi chú nâng `mcp-sdk.version` cùng `spring-ai.version`; bỏ import `spring-ai-bom` không dùng trong `tool-dev-desk-mcp/pom.xml`; thêm `-mcp` vào `docs/sdlc/README.md`.
- Thêm test cho việc ẩn tool qua MCP (`McpToolBridgeTest`, `McpConfigTest`): đã thử bỏ cơ chế ẩn thì test fail.
