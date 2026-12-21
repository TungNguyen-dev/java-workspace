# spring-http-client

HTTP interface client over `RestClient` with `@Retryable` and `@ConcurrencyLimit`.

## Run

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-core/spring-http-client spring-boot:run
```

## Try it

```bash
curl localhost:8094/catalog
```

Calls `spring-web` on port 8081, so start that module first.
