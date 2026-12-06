# Thêm một LLM provider vào `java-ai`

> Trạng thái: Active · Cập nhật: 2026-12-06 · Module: `modules/java-infra/java-ai`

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

`ProviderSpec` cho phép đặt: `baseUrl`, `model` (model mặc định), `apiKeyEnv`, `modelEnv`, `baseUrlEnv`, `apiKeyOptional()` (provider chạy cục bộ không cần key), `extraEnv`. Tên biến mặc định suy ra từ prefix (`<PREFIX>_API_KEY`, `<PREFIX>_MODEL`, `<PREFIX>_BASE_URL`); chỉ ghi đè khi provider dùng tên khác.

Sau đó:

1. Thêm hằng số mới vào nhánh `OPENAI, HUGGING_FACE, ... -> OPENAI_COMPATIBLE` của `ChatModelUtils.factoryFor`. Đây là `switch` đầy đủ trên enum, nên quên bước này thì compile lỗi.
2. Nếu muốn dùng alias trong cấu hình (như `HF` cho `HUGGING_FACE`), thêm vào `switch` của `LlmProvider.from`.
3. Nếu muốn provider được tự chọn làm mặc định khi thấy API key, thêm tên kebab-case (`LlmProvider.cliName()`) vào `LlmEnvConfig.PROVIDERS`. Thứ tự trong danh sách là thứ tự ưu tiên.
4. Nếu muốn nó xuất hiện trong dropdown của plugin dịch, thêm vào `TranslatorFactory.PROVIDERS` (`plugin-docs-trans`). Danh sách này viết tay nên dễ lệch với `LlmEnvConfig.PROVIDERS`.
5. Thêm tên biến vào `.env.example`, và ghi vào [README java-ai](../../modules/java-infra/java-ai/README.md) nếu có lưu ý riêng.

## B. API riêng

1. Thêm hằng số vào `LlmProvider` với `ProviderSpec.nativeApi(prefix)`.
2. Tạo `XxxChatModelFactory implements ChatModelFactory` trong `tungnn.tutor.java.ai.factory`. Interface chỉ có một method: `ChatModel create(LlmClientProperties properties)`. Đọc `baseUrl`, `apiKey`, `model`, `temperature`, `maxTokens`, `timeout`, `maxRetries` và `extra(key)` từ `properties`, như `OpenAiCompatibleChatModelFactory`.
3. Khai báo instance `private static final` và thêm `case` trong `ChatModelUtils.factoryFor`.
4. Thêm phụ thuộc Spring AI tương ứng vào `modules/java-infra/java-ai/pom.xml`. Dùng artifact model (không dùng starter) để không kéo auto-config.
5. Làm các bước 2–5 của mục A nếu áp dụng.

## Kiểm tra

- `LlmClientPropertiesTest` và `ChatModelUtilsTest` là nơi thêm test cho cấu hình và việc chọn factory.
- Thêm một nhánh vào `LlmClientLiveIT` (gắn `@EnabledIfEnvironmentVariable`) nếu muốn thử với dịch vụ thật. Xem [testing.md](testing.md).
- Biến thiếu (API key, base URL bắt buộc, model) làm `LlmClientProperties` ném `IllegalArgumentException` kèm tên biến cần đặt.
