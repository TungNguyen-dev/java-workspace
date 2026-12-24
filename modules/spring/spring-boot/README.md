# spring-boot

Spring Boot demos.

| Module | Demo | Port | Infrastructure |
| --- | --- | --- | --- |
| [spring-boot-basics](spring-boot-basics/README.md) | Minimal Spring Boot application | - | |
| [spring-actuator](spring-actuator/README.md) | Health, info, metrics, Prometheus, a custom health indicator and endpoint. | 8092 |  |

## Run

Run from the repository root:

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-boot/spring-boot-basics spring-boot:run
```

## Test

Tests that need infrastructure use Testcontainers, so Docker must be running.

```bash
mvn install -DskipTests
mvn -f modules/spring/spring-boot/pom.xml verify
```
