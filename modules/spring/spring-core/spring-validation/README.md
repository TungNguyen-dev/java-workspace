# spring-validation

Bean Validation: custom constraint, validation groups and `@Validated` services.

## Run

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-core/spring-validation spring-boot:run
```

## Try it

```bash
curl -X POST localhost:8083/api/books -H 'Content-Type: application/json' -d '{"title":"","isbn":"123"}'
```
