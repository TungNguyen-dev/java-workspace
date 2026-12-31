# Tech stack

> Trạng thái: Active · Cập nhật: 2026-12-31 · Module: `pom.xml`, `modules/java/java-base/java-base-starter/pom.xml`, `modules/spring/spring-core/pom.xml`

Phiên bản trong bảng lấy từ các `pom.xml` (cột Ghi chú nêu file) tại thời điểm cập nhật. `pom.xml` là nguồn đúng; khi nâng phiên bản, sửa bảng này.

| Thành phần | Phiên bản | Ghi chú |
| --- | --- | --- |
| JDK | 25 | `java.version` ở `java-base-starter` |
| Spring Boot | 4.2.1 | `spring-boot.version` ở `java-base-starter`; parent của `modules/spring/spring-core/pom.xml` |
| Spring AI | 2.1.1 | `spring-ai.version` ở `java-base-starter` và `modules/spring/spring-ai-agent/pom.xml` |
| MCP SDK | 2.2.1 | `mcp-sdk.version` ở `java-base-starter` |
| anthropic-java | 3.27.0 | `anthropic-java.version` ở `java-base-starter` |
| Jackson | 3.1.9 (Jackson 2: 2.21.9) | `jackson.version`, `jackson2.version` ở `java-base-starter`, bằng bản Spring Boot quản lý; package `tools.jackson.*` |
| pf4j | 3.14.1 | Nạp plugin Dev Desk; `pf4j.version` ở `modules/tool/tool-dev-desk/pom.xml` |
| SLF4J / Log4j2 | 2.0.20 / 2.26.1 | Backend ở root pom, xem [ADR 0003](../decisions/0003-logging-resource-only.md) |
| JUnit Jupiter | 6.1.3 | Test |
| Mockito / AssertJ | 5.11.0 / 3.27.6 | Test |
| fmt-maven-plugin | 2.27.0.2 | Định dạng với `open-java-format` 21.1.2 |
| maven-compiler / surefire | 3.14.0 / 3.5.4 | Compiler có `parameters=true`; surefire đặt `-Dnet.bytebuddy.experimental=true` cho JDK 25 |

## Điểm cần nhớ khi nâng phiên bản

- Từ Spring AI 2.1, provider Anthropic xác thực bằng `Authorization: Bearer` thay vì `X-Api-Key`; proxy đặt qua `ANTHROPIC_BASE_URL` phải chấp nhận Bearer. Token cache đã nằm trong prompt tokens Spring AI báo, cho mọi provider. Nguồn: README `java-ai`.
- `ChatMemory` bị deprecated từ Spring AI 2.1, xem [ADR 0002](../decisions/0002-spring-ai-session-memory.md).
- Hai endpoint báo cáo usage của Anthropic được Anthropic đánh dấu legacy; path là hằng số trong `AnthropicUsageProvider`. Nguồn: README `java-ai`.
