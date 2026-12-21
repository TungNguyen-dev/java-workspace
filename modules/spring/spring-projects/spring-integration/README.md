# spring-integration

Integration flow: poll `*.txt` files, drop blank ones, upper-case, write out.

## Run

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-projects/spring-integration spring-boot:run
```

## Try it

```bash
echo hello > modules/spring/spring-projects/spring-integration/target/demo/in/a.txt
cat modules/spring/spring-projects/spring-integration/target/demo/out/a.txt
```
