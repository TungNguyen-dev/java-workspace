# spring-projects

Demos of Spring projects beyond the framework: data, security, batch, integration, messaging and file import.

| Module | Demo | Port | Infrastructure |
| --- | --- | --- | --- |
| [spring-data-jpa](spring-data-jpa/README.md) | Spring Data JPA: derived and JPQL queries, projections, paging, transactions, Flyway. | 8084 | Postgres |
| [spring-data-redis](spring-data-redis/README.md) | `StringRedisTemplate`, Redis repositories and pub/sub. | 8085 | Redis |
| [spring-security](spring-security/README.md) | Form and basic login, self-issued JWT resource server, method security. | 8091 |  |
| [spring-keycloak](spring-keycloak/README.md) | Keycloak login with OIDC, bearer token API with realm roles, user management through the Admin API. | 8097 (web), 8098 (API) | Keycloak (port 8180) |
| [spring-batch](spring-batch/README.md) | Chunk-oriented CSV import with filtering, skip and a JDBC job repository. | 8089 | Postgres |
| [spring-integration](spring-integration/README.md) | Integration flow: poll `*.txt` files, drop blank ones, upper-case, write out. | - |  |
| [spring-kafka](spring-kafka/README.md) | `KafkaTemplate`, `@KafkaListener`, retry topics and a dead letter topic. | 8087 | Kafka (port 9092) |
| [spring-amqp](spring-amqp/README.md) | RabbitMQ direct and topic exchanges with a dead letter queue. | 8088 | RabbitMQ (console on 15672, demo/demo) |
| [spring-vault](spring-vault/README.md) | `VaultTemplate`, a KV v2 secret loaded into the `Environment`, reads and writes. | 8095 | Vault (dev mode, port 8200) |
| [spring-file-import](spring-file-import/README.md) | Upload and import of CSV, XLSX and JSON files with per-row errors, a web page and a REST API, on SQLite. | 8096 |  |

Each demo is split into `interfaces`, `application`, `domain` and `infrastructure` packages, checked by its `LayerDependencyTest`; the rules are in [docs/sdlc/spring-demo.md](../../../docs/sdlc/spring-demo.md#tầng-ddd).

## Run

Run from the repository root:

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-projects/spring-data-jpa spring-boot:run
```

## Test

Tests that need infrastructure use Testcontainers, so Docker must be running for the group. `spring-file-import` uses SQLite and needs none.

```bash
mvn install -DskipTests
mvn -f modules/spring/spring-projects/pom.xml verify
```
