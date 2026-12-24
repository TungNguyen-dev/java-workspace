# spring-web

REST CRUD, `ProblemDetail` errors and header-based API versioning.

## Run

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-core/spring-web spring-boot:run
```

## Try it

```bash
curl -X POST localhost:8081/api/books -H 'Content-Type: application/json' -d '{"title":"Dune","author":"Herbert"}'
curl localhost:8081/api/books/1
curl localhost:8081/api/books/1 -H 'X-API-Version: 2'
```
