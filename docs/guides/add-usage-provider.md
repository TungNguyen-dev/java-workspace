# Thêm một provider đọc usage/cost

> Trạng thái: Active · Cập nhật: 2026-12-30 · Module: `modules/java/java-infra/java-composite/java-ai`, `tool-ai-usage-core`, `plugin-ai-usage`

Package `tungnn.tutor.java.ai.usage` của `java-ai` đọc usage, số dư và chi phí từ phía provider rồi gộp thành một báo cáo. Provider được nạp bằng `ServiceLoader`, nên thêm provider không phải sửa `UsageService`, `tool-ai-usage-core` hay plugin.

## Các bước

1. Tạo class `XxxUsageProvider implements UsageProvider` trong `tungnn.tutor.java.ai.usage.provider.<tên>`. Cần cài:

   | Method | Ý nghĩa |
   | --- | --- |
   | `id()` | Định danh ngắn, chữ thường (`anthropic`, `deepseek`, `gemini`). Dùng làm giá trị của param `provider` trong tool |
   | `displayName()` | Tên hiển thị |
   | `capabilities()` | Tập con của `UsageCapability`: `BALANCE`, `TOKENS`, `REQUESTS`, `COST` |
   | `configHint()` | Câu nói biến nào cần đặt; hiện trên form tool và khi `NOT_CONFIGURED` |
   | `isConfigured(UsageContext)` | `true` khi đủ thông tin gọi API |
   | `fetch(UsageQuery, UsageContext)` | Trả `UsageSnapshot`; lỗi thì ném `UsageException` |

2. Đọc cấu hình qua `UsageContext.value(key)` hoặc `value(key, fallback)`, không đọc `System.getenv` trực tiếp. Hàm tra này đi qua `LlmEnvConfig.lookup()` nên hỗ trợ cả `llm.properties`, xem [configuration.md](configuration.md).
3. Dùng các record trong `model` (`Money`, `Balance`, `TokenUsage`, `RequestCount`, `CostLine`, `UsageSnapshot`) và `UsageHttpUtils` cho HTTP.
4. Thêm tên đầy đủ của class vào `src/main/resources/META-INF/services/tungnn.tutor.java.ai.usage.spi.UsageProvider` (mỗi dòng một class).
5. Ghi provider, dữ liệu trả về và biến môi trường vào bảng Providers trong [README java-ai](../../modules/java/java-infra/java-composite/java-ai/README.md#provider-usage), và thêm vào `.env.example` (biến phải điền ở phần 1, biến tuỳ chọn do project đặt tên ở phần 2 dạng comment).

Chỉ khai báo capability mà API của provider thực sự trả. Ví dụ DeepSeek chỉ có `BALANCE` (không có API token/chi phí theo ngày), nên provider thêm warning chỉ sang trang Usage của nền tảng.

## Hành vi `UsageService` cần biết

- Các provider được gọi song song (virtual thread). Một provider lỗi không làm hỏng báo cáo: kết quả của nó là `ERROR` kèm thông báo.
- Mỗi provider có timeout (`UsageContext.DEFAULT_TIMEOUT` = 30 giây); quá hạn thì `ERROR` "Timed out".
- Id provider được so không phân biệt hoa thường ở cả hai phía (param `provider` và `id()`).
- Id được yêu cầu mà không có provider nào khớp thì báo `ERROR` "Unknown provider '<id>' (installed: ...)" thay vì bị bỏ qua.
- Provider mà `isConfigured` trả `false` được báo `NOT_CONFIGURED` kèm `configHint()`, không gọi `fetch`.
- `UsageService.loadInstalled()` dùng classloader của `UsageProvider` để nạp service. Lý do: [ADR 0004](../decisions/0004-plugin-classloader-rules.md).

## Test

- Viết `XxxUsageProviderTest` chạy với HTTP stub cục bộ và fixture JSON (xem `AnthropicUsageProviderTest`).
- Thêm một test có điều kiện biến môi trường vào `UsageProviderLiveIT`. Xem [testing.md](testing.md).
