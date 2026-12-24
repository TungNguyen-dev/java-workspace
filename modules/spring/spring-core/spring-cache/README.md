# spring-cache

`@Cacheable`, `@CachePut`, `@CacheEvict` on Caffeine, or Redis with the `redis` profile.

## Run

Needs Docker. Infrastructure: Redis (`redis` profile only), started from `compose.yaml`. When running from an IDE, set the working directory to this module.

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-core/spring-cache spring-boot:run
```

## Try it

```bash
curl localhost:8090/api/products/1
curl -X PUT localhost:8090/api/products -H 'Content-Type: application/json' -d '{"id":"1","name":"Pen"}'
curl -X DELETE localhost:8090/api/products/1
```

Redis profile: add `-Dspring-boot.run.profiles=redis` to the run command.
