# spring-batch

Chunk-oriented CSV import with filtering, skip and a JDBC job repository.

## Run

Needs Docker. Infrastructure: Postgres, started from `compose.yaml`. When running from an IDE, set the working directory to this module.

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-projects/spring-batch spring-boot:run
```

## Try it

```bash
curl -X POST localhost:8089/jobs/import
```
