# spring-kafka

`KafkaTemplate`, `@KafkaListener`, retry topics and a dead letter topic.

## Run

Needs Docker. Infrastructure: Kafka (port 9092), started from `compose.yaml`. When running from an IDE, set the working directory to this module.

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-projects/spring-kafka spring-boot:run
```

## Try it

```bash
curl -X POST localhost:8087/api/orders -H 'Content-Type: application/json' -d '{"id":"a","quantity":1}'
curl -X POST localhost:8087/api/orders -H 'Content-Type: application/json' -d '{"id":"b","quantity":0}'
curl localhost:8087/api/orders
```
