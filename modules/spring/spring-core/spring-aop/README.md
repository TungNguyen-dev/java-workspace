# spring-aop

`@Before`, `@Around` on a custom annotation and `@AfterThrowing`.

## Run

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-core/spring-aop spring-boot:run
```

## Try it

```bash
curl 'localhost:8093/add?a=1&b=2'
curl 'localhost:8093/divide?a=1&b=0'
```
