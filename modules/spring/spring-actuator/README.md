# spring-actuator

Health, info, metrics, Prometheus, a custom health indicator and endpoint.

## Run

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-actuator spring-boot:run
```

## Try it

```bash
curl localhost:8092/actuator/health
curl -X POST localhost:8092/actuator/inventory -H 'Content-Type: application/json'
curl localhost:8092/actuator/prometheus
```
