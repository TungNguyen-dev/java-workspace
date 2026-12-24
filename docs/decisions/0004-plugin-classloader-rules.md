# 0004. Quy tắc classloader cho plugin Dev Desk

> Trạng thái: Accepted · Cập nhật: 2026-12-06 · Module: `modules/tool/tool-dev-desk/tool-dev-desk-core`, `modules/java/java-infra/java-composite/java-ai`

ADR này gom hai quy tắc có lý do được ghi ngay trong comment của code. Lý do chọn cơ chế nạp plugin bằng zip (pf4j) chưa được ghi lại ở đâu, nên không nằm trong ADR này.

## Bối cảnh

Mỗi plugin là một zip, nạp lúc runtime bởi pf4j vào classloader riêng, bên dưới classloader của host (Spring Boot app).

## Quyết định

1. `PluginService` tạo `IsolatedPluginClassLoader` thay cho `PluginClassLoader` mặc định. Loader này ẩn các file `META-INF/services/io.micrometer.context.*` của host: `getResources` với tên bắt đầu bằng tiền tố đó chỉ tìm trong plugin.
2. Code của plugin cần `ServiceLoader` phải truyền classloader tường minh, không dựa vào context classloader. `UsageService.loadInstalled()` dùng `UsageProvider.class.getClassLoader()`.

## Lý do

- Quy tắc 1, từ comment trong `IsolatedPluginClassLoader`: host liệt kê provider (spring-security) mà interface của chúng host không ship; nạp chúng từ plugin có bundle micrometer context-propagation gây `NoClassDefFoundError`.
- Quy tắc 2, từ comment trong `UsageService.loadInstalled`: trong plugin pf4j, context classloader là của host nên không thấy file services nằm trong plugin.

## Hệ quả

- Plugin dùng `ServiceLoader` phải lấy loader từ class của chính nó.
- Code chạy trên thread khác (ví dụ virtual thread) phải set lại context classloader; `UsageService.fetch` đã làm việc này, và tool dùng `PluginClassLoaderUtils.withPluginClassLoader` để bọc lúc thực thi.
- Chi tiết runtime: [../subsystems/dev-desk.md](../subsystems/dev-desk.md).

## Nguồn

- `modules/tool/tool-dev-desk/tool-dev-desk-core/src/main/java/tungnn/tutor/java/tool/hub/core/IsolatedPluginClassLoader.java`
- `modules/java/java-infra/java-composite/java-ai/src/main/java/tungnn/tutor/java/ai/usage/UsageService.java`
