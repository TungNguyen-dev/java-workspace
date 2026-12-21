# spring-data-redis

`StringRedisTemplate`, Redis repositories and pub/sub.

## Run

Needs Docker. Infrastructure: Redis, started from `compose.yaml`. When running from an IDE, set the working directory to this module.

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-projects/spring-data-redis spring-boot:run
```

## Try it

```bash
curl -X POST localhost:8085/counters/visits
curl -X POST localhost:8085/sessions/ann
curl localhost:8085/sessions/ann
curl -X POST localhost:8085/messages -H 'Content-Type: text/plain' -d hello
curl localhost:8085/messages
```
