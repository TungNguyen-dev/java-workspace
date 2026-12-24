# Thêm một plugin vào Dev Desk

> Trạng thái: Active · Cập nhật: 2026-12-21 · Module: `modules/tool/tool-dev-desk`

Một plugin là một zip, nạp lúc runtime bởi pf4j. Mỗi `ToolExtension` trong plugin trở thành một tool, và giao diện của nó được dựng tự động từ `params()`. Mẫu nhỏ nhất để bắt chước: `plugin-base64`.

## Cấu trúc module

```text
modules/tool/tool-dev-desk/tool-dev-desk-plugins/plugin-<tên>/
├── pom.xml
└── src/main/
    ├── assembly/plugin.xml          # đóng gói zip, copy từ plugin-base64
    ├── java/.../<Tên>Plugin.java
    └── resources/plugin.properties
```

## Các bước

1. **pom.xml**: copy từ `plugin-base64/pom.xml`. Điểm quan trọng:
   - parent là `tool-dev-desk`, `relativePath` `../../pom.xml`.
   - `tool-dev-desk-api` và `pf4j` ở scope `provided` (host đã có sẵn).
   - Resource bật `filtering` để `${project.version}` trong `plugin.properties` được thay.
   - `pf4j` nằm trong `annotationProcessorPaths` của `maven-compiler-plugin`, để sinh file `extensions.idx` cho `@Extension`.
   - `maven-assembly-plugin` chạy ở phase `package` với descriptor `src/main/assembly/plugin.xml`, `appendAssemblyId=false`.
   - Thêm core tool mà plugin dùng làm phụ thuộc bình thường (ví dụ `tool-ai-usage-core`); chúng được đóng vào `lib/` của zip.
   - Plugin chỉ phụ thuộc `tool-dev-desk-api` và module trong `tool-core`, không gọi thẳng `java-infra`; thiếu gì thì thêm vào core. Thêm plugin vào `modules/workspace-rules/src/test/resources/layers.properties`, xem [ADR 0006](../decisions/0006-module-layers.md).
2. **plugin.properties**:

   ```properties
   plugin.id=<tên>
   plugin.class=tungnn.tutor.java.tool.hub.plugin.<tên>.<Tên>Plugin
   plugin.version=${project.version}
   plugin.provider=tungnn
   plugin.description=<mô tả ngắn>
   ```

3. **Code**: một class `extends org.pf4j.Plugin`, bên trong hoặc cạnh nó là một hoặc nhiều class `@Extension` cài `ToolExtension`:
   - `descriptor()` trả `ToolDescriptor(id, name, description, category, layout)`. `layout` là một trong `ToolLayout.AUTO | FORM | TRANSFORM | FILE | TABLE`.
   - `params()` trả danh sách `ParamSpec(name, type, required, label, default, hint)` (`hint` hiện dưới ô nhập trên form; `withMcpHint(text)` thêm mô tả chỉ dành cho schema MCP, ghi đè `hint` ở đó; `withLocked()` hiện ô boolean ở trạng thái đã tick và bị khóa, dùng cho tùy chọn luôn bật; cả form lẫn MCP đều luôn gán `true` cho ô này dù trình duyệt không gửi gì). `type` là một chuỗi như `text`, `number`, `boolean`, `file`, `files`, `folder` hoặc `enum:a|b|c`.
   - `execute(ToolContext, Map<String,Object>)` trả `ToolResult.ok(data)` hoặc `ToolResult.fail(msg)`; `ToolResult.incomplete(data, msg)` cho kết quả một phần. Ném `ToolException` cho lỗi người dùng cần thấy.
   - `init(ToolContext)` và `destroy()` là tùy chọn. `ToolContext` có `logger()` và `dataDir()` (thư mục dữ liệu riêng của plugin).
   - Kiểu của `data` quyết định cách hiển thị: chuỗi/số → text, `Map` → bảng Key/Value, danh sách `Map` → bảng nhiều cột, `ToolFile` → nút tải về, kiểu khác → JSON. Xem `ResultViewFactory`.
4. **Đăng ký module**: thêm `<module>tool-dev-desk-plugins/plugin-<tên></module>` vào `modules/tool/tool-dev-desk/pom.xml` (trước `tool-dev-desk-app`).
5. **Build và nạp**: `mvn -f modules/tool/tool-dev-desk/pom.xml clean package -DskipTests` ghi zip vào `modules/tool/tool-dev-desk/dist/plugins`. Copy zip vào `DEV_DESK_PLUGINS_DIR` (xem [tools/README.md](../../tools/README.md#run-dev-desk)); với `DEV_DESK_WATCH=true` app tự nạp lại.
6. **Tài liệu**: thêm dòng vào bảng Plugins ở [README Dev Desk](../../modules/tool/tool-dev-desk/README.md#plugins), tạo README ngắn cho plugin, và thêm module vào lệnh `mvn -pl ...` trong `tools/README.md` nếu plugin nằm trong bộ chạy mặc định.

## Điều cần chú ý

- **Classloader.** Code chạy trong plugin cần `ServiceLoader` hoặc tài nguyên của plugin phải dùng classloader của chính class plugin. Bọc phần thực thi bằng `PluginClassLoaderUtils.withPluginClassLoader(<Class>.class, ...)` như `AiUsageTool.execute`. Xem [ADR 0004](../decisions/0004-plugin-classloader-rules.md).
- **Cấu hình LLM.** Dùng `LlmEnv.of(dataDir, dataDir.getParent())` (`tool-llm-core`) để cùng một `llm.properties` ở data root phục vụ mọi plugin, như `AiUsageTool.init`.
- **Tham số LLM.** Dùng `LlmParamUtils.specs("", "LLM", required, LlmCatalogUtils.modelKeysByProvider(true), LlmCatalogUtils.effortKeysByModel(), defaultProvider, defaultModel, group)` để form lọc model theo provider và effort theo model, rồi `LlmEnv.requireChoice(LlmParamUtils.ENV_DEFAULT_PREFIX, provider, model, effort, temperature)` để gộp với mặc định `DEV_DESK_DEFAULT_*`; mẫu: `LlmChatTool`.
- **Nhóm con.** Đặt `group` là `ParamSpec.advancedSubgroup("LLM translate")` để gom các field vào một hộp thu gọn bên trong Advanced (chỉ Advanced có nhóm con). Trên form, nhãn bắt đầu bằng tên nhóm (mọi nhóm có tên, gồm cả nhóm con) được rút gọn ("LLM translate provider" thành "Provider"); MCP vẫn nhận nhãn đầy đủ. Mẫu: `TcmDocTransTool`.
- **Tool thử nghiệm.** Gắn `@Experimental` lên class tool để ẩn nó cho tới khi `DEV_DESK_SHOW_EXPERIMENTAL=true`.
- **Kiểm thử.** Cho phụ thuộc vào constructor package-private để test không cần mạng, như `AiUsageTool(AiUsageService, UnaryOperator<String>, Clock)`.
- **Giới hạn plugin được nạp.** `DEV_DESK_ALLOWED_PLUGINS` (danh sách `plugin.id` cách nhau bằng dấu phẩy); rỗng nghĩa là cho phép tất cả.
- **Pipeline.** Tool có tham số kiểu `file` có thể làm bước trong pipeline, xem [../subsystems/dev-desk.md](../subsystems/dev-desk.md#pipeline).
