# Testing

> Trạng thái: Active · Cập nhật: 2026-12-24 · Module: toàn workspace

Stack test: JUnit Jupiter, AssertJ, Mockito, Testcontainers, đóng gói trong module `java-testing` (root `pom.xml` kéo vào với scope `test`; module Spring Boot tự khai báo). `java-testing` cũng chứa `junit-platform.properties`, `log4j2-test.xml` và helper `StubServer`, `FixtureUtils`. Surefire chạy với `-Dnet.bytebuddy.experimental=true` để Mockito/ByteBuddy chạy được trên JDK 25.

Testcontainers: `java-testing` chỉ kéo vào `testcontainers` và `testcontainers-junit-jupiter`. Module cần container cụ thể (postgresql, kafka, rabbitmq, vault) tự khai báo với scope `test`, không ghi version. Version do `testcontainers-bom` trong `java-base-starter` quản lý; module Spring Boot theo Spring Boot BOM và khai báo thêm `spring-boot-testcontainers`.

## Hai loại test

| Loại | Tên | Chạy khi | Cần gì |
| --- | --- | --- | --- |
| Unit test | `*Test` | `mvn test` / `mvn verify` | Không cần mạng hay key. Dịch vụ ngoài được thay bằng stub hoặc mock |
| Live IT | `*LiveIT` | Chỉ khi chạy tường minh | API key hoặc dịch vụ thật |

Live IT không chạy trong build thường vì surefire chỉ nhặt `*Test` theo mặc định. Chúng còn tự bỏ qua (skipped) khi thiếu biến môi trường, nhờ `@EnabledIfEnvironmentVariable`.

## Điều kiện bật live IT

| Test | Điều kiện |
| --- | --- |
| `LlmClientLiveIT` (`java-ai`) | `LLM_LIVE_TEST=true` cho cả class, cộng một biến cho từng provider: `GEMINI_API_KEY`, `OPENAI_API_KEY`, `ANTHROPIC_API_KEY`, `DEEPSEEK_API_KEY`, `OLLAMA_NATIVE_BASE_URL` |
| `UsageProviderLiveIT` (`java-ai`) | Từng provider bật theo biến của nó: `ANTHROPIC_ADMIN_KEY`, `DEEPSEEK_API_KEY`, `GOOGLE_CLOUD_PROJECT`; phần cost của Gemini cần thêm `GEMINI_BILLING_TABLE` |
| `ClaudeLiveIT` (`java-claude-code`) | Xem điều kiện trong class |
| `PostgresMetadataExtractStrategyLiveIT` (`tool-db-schema-core`) | `DB_LIVE_TEST=true` và Docker đang chạy (Testcontainers `postgres:17`) |

## Lệnh

```bash
mvn test                                         # unit test toàn workspace
mvn -pl modules/java/java-infra/java-composite/java-ai -am test      # một module và phụ thuộc của nó

set -a; source dev.env; set +a
mvn -pl modules/java/java-infra/java-composite/java-ai verify -Dtest=UsageProviderLiveIT -Dsurefire.failIfNoSpecifiedTests=false
```

Lệnh cuối lấy từ README `java-ai`. Khi chạy live IT, nạp `dev.env` trước để các biến điều kiện có mặt.

## Cách viết test cho code gọi dịch vụ ngoài

- `java-ai`: unit test chạy với `StubServer` (từ `java-testing`) và fixture JSON đọc bằng `FixtureUtils`; `UsageServiceTest` dùng provider giả (`Fake`) để kiểm tra cô lập lỗi và timeout.
- `java-ai`: test với `ChatModel` giả (xem `SpringAiLlmClientTest`, `LlmClientChatTest`).
- Dev Desk: test tool bằng cách tiêm phụ thuộc qua constructor package-private, ví dụ `AiUsageTool(AiUsageService, UnaryOperator<String>, Clock)`.
- Test không được phụ thuộc secret thật. Test cần key phải là `*LiveIT` và có điều kiện môi trường.
