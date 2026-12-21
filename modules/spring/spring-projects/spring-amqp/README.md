# spring-amqp

RabbitMQ direct and topic exchanges with a dead letter queue.

## Run

Needs Docker. Infrastructure: RabbitMQ (console on 15672, demo/demo), started from `compose.yaml`. When running from an IDE, set the working directory to this module.

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-projects/spring-amqp spring-boot:run
```

## Try it

```bash
curl -X POST localhost:8088/tasks/build
curl -X POST localhost:8088/tasks/fail-build
curl -X POST localhost:8088/events/created
curl localhost:8088/messages
```
