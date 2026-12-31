# spring-core

Spring Framework demos plus the shared parent `pom.xml` (Spring Boot 4.2.1) that every `spring-*` module inherits.

| Module | Demo | Port | Infrastructure |
| --- | --- | --- | --- |
| [spring-web](spring-web/README.md) | REST CRUD, `ProblemDetail` errors and header-based API versioning. | 8081 |  |
| [spring-validation](spring-validation/README.md) | Bean Validation: custom constraint, validation groups and `@Validated` services. | 8083 |  |
| [spring-webflux](spring-webflux/README.md) | Reactive controller, functional routes, `WebClient` and server-sent events. | 8082 |  |
| [spring-websocket](spring-websocket/README.md) | STOMP chat over WebSocket with a SockJS page. | 8086 |  |
| [spring-scheduling](spring-scheduling/README.md) | `@Scheduled` fixed rate and cron, `@Async` on virtual threads. | - |  |
| [spring-cache](spring-cache/README.md) | `@Cacheable`, `@CachePut`, `@CacheEvict` on Caffeine, or Redis with the `redis` profile. | 8090 | Redis (`redis` profile only) |
| [spring-aop](spring-aop/README.md) | `@Before`, `@Around` on a custom annotation and `@AfterThrowing`. | 8093 |  |
| [spring-http-client](spring-http-client/README.md) | HTTP interface client over `RestClient` with `@Retryable` and `@ConcurrencyLimit`. | 8094 |  |

## Run

Run from the repository root:

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-core/spring-web spring-boot:run
```

## Test

Tests that need infrastructure use Testcontainers, so Docker must be running.

```bash
mvn install -DskipTests
mvn -f modules/spring/spring-core/pom.xml verify
```
