# Dev Desk: plugin runtime, classloader, pipeline

> Trạng thái: Active · Cập nhật: 2026-12-25 · Module: `modules/tool/tool-dev-desk`

Dev Desk là web UI (Spring MVC + Thymeleaf) tự dựng giao diện cho từng tool từ khai báo tham số của tool. Tool nằm trong plugin (zip) nạp lúc runtime. Bảng module, plugin và định dạng pipeline nằm ở [README Dev Desk](../../modules/tool/tool-dev-desk/README.md); cấu hình ở [README tool-dev-desk-app](../../modules/tool/tool-dev-desk/tool-dev-desk-app/README.md#configuration).

## Các lớp

| Module | Vai trò |
| --- | --- |
| `tool-dev-desk-api` | Hợp đồng plugin: `ToolExtension` (extends `org.pf4j.ExtensionPoint`), `ToolDescriptor`, `ParamSpec`, `ToolResult`, `ToolContext`, `ToolFile`, `ToolLayout`, `@Experimental` |
| `tool-dev-desk-core` | `PluginService`, `PluginWatcher`, `IsolatedPluginClassLoader`, `ToolRegistry`, `DefaultToolContext`, gói `pipeline`, gói `job` (`JobService`, `JobHistory`), gói `view` (`FieldViewFactory`, `ResultViewFactory`) |
| `tool-dev-desk-mcp` | Cầu nối MCP server: `McpToolBridge`, `McpInputBinder`, `McpSchemaUtils`, `McpResultMapper`, `McpOutputStore`, `McpOriginFilter` |
| `tool-dev-desk-app` | Ứng dụng Spring Boot: `HubConfig`, `HubProperties`, `ToolController`, `ToolCatalog`, `JobConfig`, `McpConfig`, `RunStore` |
| `plugin-*` | Mỗi plugin là một zip độc lập, chỉ phụ thuộc `tool-dev-desk-api` và module của `tool-core` |

## Vòng đời plugin

```mermaid
sequenceDiagram
    participant FS as plugins dir (*.zip)
    participant W as PluginWatcher
    participant S as PluginService
    participant R as ToolRegistry
    participant UI as ToolCatalog / ToolController

    Note over S: khởi động: loadAll()
    FS->>S: loadAll() nạp mọi zip
    S->>S: pf4j mở zip, tạo IsolatedPluginClassLoader
    S->>R: register(pluginId, ToolExtension, ToolContext)
    FS-->>W: zip tạo/sửa/xóa
    W->>W: debounce 700 ms, chờ file ổn định
    W->>S: loadOne(zip) hoặc unloadZip(zip)
    S->>R: unregisterPlugin / register
    UI->>R: all(), entry(id)
```

- `PluginService.loadAll()` nạp mọi zip trong `DEV_DESK_PLUGINS_DIR`. Plugin có `plugin.id` ngoài `DEV_DESK_ALLOWED_PLUGINS` (nếu danh sách không rỗng) bị bỏ qua (`isAllowed`).
- Mỗi zip được pf4j giải nén cạnh nó; `PluginService` đọc descriptor từ `plugin.properties` (hoặc `MANIFEST`). `unloadZip` xóa thư mục đã giải nén.
- Với `DEV_DESK_WATCH=true`, `PluginWatcher` (chạy bởi `PluginWatcherLifecycle`) theo dõi thư mục. Sự kiện được debounce 700 ms và chờ file ngừng thay đổi (kiểm tra mỗi 300 ms, tối đa 20 lần) trước khi nạp, để không đọc zip đang được copy dở. Chỉ file `.zip` không bắt đầu bằng dấu chấm được xét.
- Với mỗi `ToolExtension` của plugin, `registerExtensions` gọi `ToolRegistry.register(pluginId, ext, context)`. Lỗi của một extension chỉ được log, không dừng cả plugin.
- `ToolContext` do `DefaultToolContext` cấp: một logger và `dataDir` riêng cho plugin dưới `DEV_DESK_DATA_DIR`.

## Classloader

`PluginService` thay `PluginClassLoader` mặc định bằng `IsolatedPluginClassLoader` (cha là classloader của host). Hệ quả cần nhớ khi viết plugin: `ServiceLoader` và tài nguyên của plugin phải được tìm bằng classloader của chính class plugin. Lý do và các quy tắc đã ghi lại: [ADR 0004](../decisions/0004-plugin-classloader-rules.md). `PluginClassLoaderUtils.withPluginClassLoader` (trong `tool-dev-desk-api`) bọc phần thực thi tool để đặt context classloader đúng.

## Từ tham số tới giao diện

1. `ToolCatalog.view(ext)` gọi `descriptor()` và `params()` rồi dựng `ToolView` qua `FieldViewFactory` và `LayoutResolver` (theo `ToolLayout`).
2. Tool gắn `@Experimental` bị ẩn trừ khi `DEV_DESK_SHOW_EXPERIMENTAL=true`; truy cập trực tiếp tool bị ẩn trả về thông báo riêng (`isHiddenAsExperimental`).
3. Tool lỗi khi dựng view bị ghi log và ẩn khỏi UI thay vì làm hỏng cả danh sách.
4. View được cache theo `id` và chỉ dùng lại khi cùng instance extension; pipeline không được cache vì tham số của nó phụ thuộc plugin khác.
5. `ToolController` nhận form và tạo job nền (xem dưới); `ResultViewFactory` chọn cách hiển thị theo kiểu của `ToolResult.data()`; file trả về đi qua `DownloadStore`.

Thứ tự tool và nhóm ở sidebar cấu hình bằng `hub.sidebar.categories` và `hub.sidebar.tools` (`HubProperties.Sidebar`).

## Chạy tool bất đồng bộ

1. `POST /tools/{id}` kiểm tra input (lỗi thì render lại form ngay), gọi `JobService.submit` rồi redirect sang `/tools/{id}/jobs/{jobId}`.
2. Mỗi job chạy `execute` trên một virtual thread, không giới hạn số job đồng thời. Trạng thái: `RUNNING`, `SUCCEEDED`, `FAILED`, `CANCELLED`.
3. Trang job poll `/tools/{id}/jobs/{jobId}/status` mỗi 2 giây và tự tải lại khi job kết thúc. Đóng tab không dừng job; mở lại URL của job để xem kết quả.
4. Cancel gửi interrupt tới thread của job. Tool bỏ qua interrupt vẫn chạy tiếp (LLM call đang chạy vẫn tốn phí), chỉ kết quả bị bỏ.
5. Trong bộ nhớ, job đã xong được giữ 30 phút, tối đa 20 job mỗi người dùng. Sau đó trang job đọc lại từ lịch sử.

## MCP server

Spring AI MCP server (Streamable HTTP, endpoint `/mcp`) biến mỗi `ToolExtension` trong `ToolRegistry` thành một MCP tool, để AI client gọi cùng các tool với web UI. Cầu nối nằm trong module [`tool-dev-desk-mcp`](../../modules/tool/tool-dev-desk/tool-dev-desk-mcp/README.md); app giữ starter, tạo bean trong `McpConfig` và gắn `McpOriginFilter` trong `SecurityConfig`. Cách dùng và biến cấu hình: [README tool-dev-desk-app](../../modules/tool/tool-dev-desk/tool-dev-desk-app/README.md#mcp-server).

1. `McpToolBridge` đồng bộ tool khi app khởi động và mỗi khi `ToolRegistry` đổi (listener `addChangeListener`, bắn sau `register` và `unregisterPlugin`). Tool `@Experimental` bị ẩn theo `Predicate<String>` mà app truyền vào (`ToolCatalog::isHiddenAsExperimental`). Chỉ tool có schema hoặc mô tả đổi mới bị gỡ rồi thêm lại; SDK tự gửi `tools/list_changed`.
2. `McpSchemaUtils` dựng JSON Schema từ `FieldView` (cùng nguồn với form web, kèm đoạn mô tả các option phụ thuộc `optionsBy`). Field có `default` hoặc `visibleWhen` không vào `required`; `McpInputBinder` điền default và kiểm tra lại giống `ParamBinder`. `file`, `files`, `folder` nhận đường dẫn local và được đọc thành `ToolFile` (tối đa 20 MB mỗi file, 1000 file mỗi thư mục).
3. Mỗi lời gọi đi qua `JobService.submit` như web UI, nên có cancel, continue-gate và lịch sử Runs (owner `anonymous` hoặc user đăng nhập). `Job.awaitSettled` chờ tối đa 45 giây; quá hạn trả job id, client tiếp tục bằng tool `dev-desk-job` (`status`, `continue`, `cancel`). Nhờ vậy tool chạy lâu không vướng timeout của client và gate của `web-crawl` do người dùng chủ động bấm tiếp.
4. File kết quả ghi vào `<DEV_DESK_DATA_DIR>/mcp-output/<uuid>/` (`McpOutputStore`, giữ 1 ngày) và trả đường dẫn, vì MCP client chạy cùng máy.
5. Bảo mật: `/mcp` miễn CSRF (client không phải trình duyệt) nhưng `McpOriginFilter` chặn `Origin` không phải loopback để chống DNS rebinding, vì tool đọc được file local theo đường dẫn. Khi bật `DEV_DESK_PASSWORD`, `/mcp` yêu cầu HTTP Basic.
6. Starter kéo Spring AI model và MCP SDK vào classpath app; plugin bundle `java-ai` vẫn nạp qua `IsolatedPluginClassLoader` và đã kiểm tra chạy được (`ai-usage`, `text-trans`).

## Lịch sử Runs

`RunStore` ghi mỗi job vào SQLite `<DEV_DESK_DATA_DIR>/runs.db`; trang `/runs` liệt kê run của người dùng hiện tại, mới nhất trước.

- Lưu: tool, trạng thái, thời gian, tham số form, lỗi, kết quả và file kết quả (`ToolFile`). File upload đầu vào không được lưu.
- Dữ liệu lưu không mã hóa, gồm cả nội dung text người dùng nhập.
- Run cũ hơn 30 ngày bị xóa khi app khởi động hoặc khi có run mới.
- Run còn `RUNNING` lúc app khởi động được đánh dấu `FAILED` ("Interrupted by an application restart"). Chỉ một instance app được dùng chung một thư mục data.
- Lỗi ghi lịch sử chỉ được log, không làm hỏng kết quả của run.

## Pipeline

Pipeline nối nhiều tool: file mà một bước trả về là file đầu vào của bước sau. Mỗi file `*.json` trong `<DEV_DESK_DATA_DIR>/pipelines/` trở thành tool `pipeline-<id>`.

- `PipelineService` (owner id `pipelines` trong registry) đọc định nghĩa bằng `PipelineLoader`, và đăng ký mỗi cái dưới dạng `PipelineTool`. `reloadIfChanged()` so một "fingerprint" (tên, kích thước, thời gian sửa) để chỉ nạp lại khi file đổi.
- `PipelineTool` được đánh dấu `@Experimental`. Form của nó gồm một param `file` và các param của từng bước, tiền tố `s1.`, `s2.`...; param nhận file của bước trước (`inputParam`, mặc định `file`) bị bỏ khỏi form.
- Khi chạy, mọi thứ kiểm tra được đều được kiểm tra trước khi bước đầu tiên tốn thời gian hay gọi LLM: tool có tồn tại, tham số có tồn tại, giá trị khớp kiểu (`enum`, `boolean`, `number`; `file`/`files`/`folder` không được gán sẵn).
- Bước nào trả `incomplete` thì pipeline dừng, giữ lại file đã có cho người dùng nhưng không đưa sang bước sau. Bước lỗi ném `ToolException` có dạng `Step N (<toolId>): <lý do>`.
- Bước không phải bước cuối phải trả đúng một file (`ToolFile`, hoặc `Map` có đúng một giá trị là `ToolFile`).

Định dạng JSON của pipeline và ví dụ `tcm-book-zh-vi`: [README Dev Desk](../../modules/tool/tool-dev-desk/README.md#tool-pipelines).

## Thêm plugin

Xem [../guides/add-dev-desk-plugin.md](../guides/add-dev-desk-plugin.md).

## Dropdown phụ thuộc và tham số LLM

- `ParamSpec.withOptionsBy(controller, map)` làm một trường `enum:` chỉ nhận các option ứng với giá trị hiện tại của trường điều khiển (`controller`). Form lọc option bằng `initDependentOptions` trong `app.js` (các select đứng theo thứ tự DOM nên đổi provider kéo theo model và effort trong một lượt); `ParamBinder` và `McpInputBinder` từ chối giá trị ngoài danh sách. Trường điều khiển trống thì không lọc.
- `LlmParamUtils.specs(...)` dựng bốn trường provider, model, effort, temperature từ `LlmCatalogUtils.modelKeysByProvider(chatOnly)` và `LlmCatalogUtils.effortKeysByModel()`: model phụ thuộc provider, effort phụ thuộc model. `LlmParamUtils.ENV_DEFAULT_PREFIX` (`DEV_DESK_DEFAULT`) là tiền tố biến môi trường mặc định cho mọi plugin; `LlmEnv.requireChoice` gộp trường form với mặc định và báo lỗi khi thiếu provider hoặc model.
- Plugin `llm-chat` ([README](../../modules/tool/tool-dev-desk/tool-dev-desk-plugins/plugin-llm-chat/README.md)) chat trực tiếp với một LLM: không có `conversation` thì mỗi tin là một lượt riêng, có `conversation` thì dùng `SessionChat` trên session trong bộ nhớ (giữ 1 giờ, nén sau 20 lượt), `reset` xóa trước khi gửi.
