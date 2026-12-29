# Thêm một LLM provider vào `java-ai`

> Trạng thái: Active · Cập nhật: 2026-12-30 · Module: `modules/java/java-infra/java-composite/java-ai`

Có hai trường hợp, chi phí rất khác nhau:

| Trường hợp | Việc cần làm |
| --- | --- |
| Endpoint tương thích OpenAI (Groq, OpenRouter, Hugging Face, vLLM...) | Chỉ thêm một hằng số vào `LlmProvider`. Không cần factory mới |
| API riêng có Spring AI model riêng (Anthropic, Mistral, Bedrock...) | Thêm hằng số `LlmProvider` + một `ChatModelFactory` + nhánh trong `ChatModelUtils.factoryFor` |

Lý do dựng thủ công thay vì auto-config: [ADR 0001](../decisions/0001-no-spring-ai-auto-configuration.md).

## A. Endpoint tương thích OpenAI

Trong `LlmProvider` thêm một hằng số dùng `ProviderSpec.openAiCompatible(prefix)`. Ví dụ đang có:

```java
HUGGING_FACE(ProviderSpec.openAiCompatible("HF")
        .baseUrl("https://router.huggingface.co/v1")
        .apiKeyEnv("HF_TOKEN")),
```

`ProviderSpec` cho phép đặt: `baseUrl`, `apiKeyEnv`, `baseUrlEnv`, `apiKeyOptional()` (provider chạy cục bộ không cần key), `extraEnv`. Tên biến mặc định suy ra từ prefix (`<PREFIX>_API_KEY`, `<PREFIX>_BASE_URL`); chỉ ghi đè khi provider dùng tên khác.

Sau đó:

1. Thêm hằng số mới vào nhánh `OPENAI, HUGGING_FACE, ... -> OPENAI_COMPATIBLE` của `ChatModelUtils.factoryFor`. Đây là `switch` đầy đủ trên enum, nên quên bước này thì compile lỗi.
2. Nếu muốn dùng alias trong cấu hình (như `HF` cho `HUGGING_FACE`), thêm vào `switch` của `LlmProvider.from`.
3. Provider không có model mặc định: tool chọn riêng provider và model, nên thêm ít nhất một hằng `LlmModel` (key ghi rõ phiên bản, ví dụ `groq-llama-3.3-70b`, kèm danh sách effort nó nhận nếu có) và đưa hằng đó vào `.models(...)` của `ProviderSpec` thì provider mới dùng được từ CLI và Dev Desk. Provider nhận effort thì gọi `.effort()` trên `ProviderSpec`, nhận temperature thì `.temperature(max)`. Model id của hằng đó lấy từ enum hoặc hằng của thư viện chính thức của provider (như `DeepSeekApi.ChatModel`, `OllamaModel`); chỉ viết tay khi thư viện không có, và thêm một dòng vào `LlmModelTest.shouldTakeEveryModelIdFromTheOfficialLibraries`.
4. Ghi biến và default vào [README java-ai](../../modules/java/java-infra/java-composite/java-ai/README.md#configuration). Thêm vào `.env.example`: API key phải điền ở phần 1, biến tuỳ chọn do project đặt tên ở phần 2 dạng comment (không thêm `*_BASE_URL` của vendor).

## B. API riêng

1. Thêm hằng số vào `LlmProvider` với `ProviderSpec.nativeApi(prefix)`.
2. Tạo `XxxChatModelFactory implements ChatModelFactory` trong `tungnn.tutor.java.ai.model.factory`. Interface chỉ có một method: `ChatModel create(LlmClientProperties properties)`. Dựng options bằng `ChatModelUtils.commonOptions(XxxChatOptions.builder(), properties)` (đặt sẵn `model`, `temperature`, `maxTokens`), rồi đọc thêm `baseUrl`, `apiKey`, `effort` (map sang option effort của Spring AI model nếu provider nhận), `timeout`, `maxRetries` và `extra(key)` từ `properties`, như `OpenAiCompatibleChatModelFactory`.
3. Khai báo instance `private static final` và thêm `case` trong `ChatModelUtils.factoryFor`.
4. Thêm phụ thuộc Spring AI tương ứng vào `modules/java/java-infra/java-composite/java-ai/pom.xml`. Dùng artifact model (không dùng starter) để không kéo auto-config.
5. Làm các bước 2–5 của mục A nếu áp dụng.

## Kiểm tra

- `LlmClientPropertiesTest` và `ChatModelUtilsTest` là nơi thêm test cho cấu hình và việc chọn factory.
- Thêm một nhánh vào `LlmClientLiveIT` (gắn `@EnabledIfEnvironmentVariable`) nếu muốn thử với dịch vụ thật. Xem [testing.md](testing.md).
- Biến thiếu (API key, base URL bắt buộc, model) làm `LlmClientProperties` ném `IllegalArgumentException` kèm tên biến cần đặt.
