# spring

Spring Boot demos, one runnable application per Spring project. They share the parent `pom.xml` here (Spring Boot 4.1.1).

| Module | Demo | Port | Infrastructure |
| --- | --- | --- | --- |
| [spring-core](spring-core/README.md) | Minimal Spring Boot application | - | |
| [spring-web](spring-web/README.md) | REST CRUD, `ProblemDetail` errors and header-based API versioning. | 8081 |  |
| [spring-validation](spring-validation/README.md) | Bean Validation: custom constraint, validation groups and `@Validated` services. | 8083 |  |
| [spring-webflux](spring-webflux/README.md) | Reactive controller, functional routes, `WebClient` and server-sent events. | 8082 |  |
| [spring-data-jpa](spring-data-jpa/README.md) | Spring Data JPA: derived and JPQL queries, projections, paging, transactions, Flyway. | 8084 | Postgres |
| [spring-data-redis](spring-data-redis/README.md) | `StringRedisTemplate`, Redis repositories and pub/sub. | 8085 | Redis |
| [spring-websocket](spring-websocket/README.md) | STOMP chat over WebSocket with a SockJS page. | 8086 |  |
| [spring-integration](spring-integration/README.md) | Integration flow: poll `*.txt` files, drop blank ones, upper-case, write out. | - |  |
| [spring-kafka](spring-kafka/README.md) | `KafkaTemplate`, `@KafkaListener`, retry topics and a dead letter topic. | 8087 | Kafka (port 9092) |
| [spring-amqp](spring-amqp/README.md) | RabbitMQ direct and topic exchanges with a dead letter queue. | 8088 | RabbitMQ (console on 15672, demo/demo) |
| [spring-batch](spring-batch/README.md) | Chunk-oriented CSV import with filtering, skip and a JDBC job repository. | 8089 | Postgres |
| [spring-scheduling](spring-scheduling/README.md) | `@Scheduled` fixed rate and cron, `@Async` on virtual threads. | - |  |
| [spring-cache](spring-cache/README.md) | `@Cacheable`, `@CachePut`, `@CacheEvict` on Caffeine, or Redis with the `redis` profile. | 8090 | Redis (`redis` profile only) |
| [spring-security](spring-security/README.md) | Form and basic login, self-issued JWT resource server, method security. | 8091 |  |
| [spring-actuator](spring-actuator/README.md) | Health, info, metrics, Prometheus, a custom health indicator and endpoint. | 8092 |  |
| [spring-aop](spring-aop/README.md) | `@Before`, `@Around` on a custom annotation and `@AfterThrowing`. | 8093 |  |
| [spring-http-client](spring-http-client/README.md) | HTTP interface client over `RestClient` with `@Retryable` and `@ConcurrencyLimit`. | 8094 |  |
| [spring-vault](spring-vault/README.md) | `VaultTemplate`, a KV v2 secret loaded into the `Environment`, reads and writes. | 8095 | Vault (dev mode, port 8200) |

## Run

Run from the repository root:

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-web spring-boot:run
```

## Test

Tests that need infrastructure use Testcontainers, so Docker must be running.

```bash
mvn install -DskipTests
mvn -f modules/spring/pom.xml verify
```
