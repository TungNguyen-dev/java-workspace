# spring-webflux

Reactive controller, functional routes, `WebClient` and server-sent events.

## Run

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-core/spring-webflux spring-boot:run
```

## Try it

```bash
curl localhost:8082/api/quotes
curl localhost:8082/fn/proxy
curl -N localhost:8082/api/quotes/stream
```
