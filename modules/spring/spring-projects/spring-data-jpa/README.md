# spring-data-jpa

Spring Data JPA: derived and JPQL queries, projections, paging, transactions, Flyway.

## Run

Needs Docker. Infrastructure: Postgres, started from `compose.yaml`. When running from an IDE, set the working directory to this module.

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-projects/spring-data-jpa spring-boot:run
```

## Try it

```bash
curl -X POST localhost:8084/api/books -H 'Content-Type: application/json' -d '{"author":"Le Guin","titles":["Earthsea"],"year":1968}'
curl 'localhost:8084/api/books?page=0&size=5'
```
