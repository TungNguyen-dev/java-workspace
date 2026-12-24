# spring-websocket

STOMP chat over WebSocket with a SockJS page.

## Run

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-core/spring-websocket spring-boot:run
```

## Try it

```bash
open http://localhost:8086
```

The page loads SockJS and stomp.js from a CDN.
