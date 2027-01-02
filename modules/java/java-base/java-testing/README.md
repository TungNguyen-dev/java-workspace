# java-testing

Shared testing module for every workspace project. It bundles:

- **Test dependencies**: JUnit Jupiter, AssertJ, Mockito (`mockito-core`, `mockito-junit-jupiter`), Testcontainers (`testcontainers`, `testcontainers-junit-jupiter`).
- **Test configuration** (resources): `junit-platform.properties` (default test timeout of 2 minutes) and `log4j2-test.xml` (compact console output, root level `WARN`, `tungnn.tutor.java` at `INFO` or `-Dlog.level` / `LOG_LEVEL`, LLM call logger `tungnn.tutor.java.ai.llm.calls` at `WARN` or `-Dlog.llm.level`, no log file).
- **Helpers** (`tungnn.tutor.java.testing`): `StubServer` (local HTTP stub that records requests) and `FixtureUtils` (reads `/fixtures/<name>` from the classpath).

## Usage

Projects that inherit the root pom already get it (scope `test`). Spring Boot projects that do not inherit the root pom add it themselves:

```xml
<dependency>
    <groupId>tungnn.tutor.java</groupId>
    <artifactId>java-testing</artifactId>
    <version>${java-testing.version}</version>
    <scope>test</scope>
</dependency>
```

## Rules

- Do not add your own `junit-platform.properties` or `log4j2-test.xml` to a module; JUnit warns when several `junit-platform.properties` are on the classpath.
- Its parent is `java-base-starter`, not the root pom: the root depends on this module, so inheriting from the root would create a cycle.
- Specific containers (`testcontainers-postgresql`, `testcontainers-kafka`, ...) are not bundled: the module that uses one declares it with scope `test` and no version.
- The Testcontainers version is managed by the BOM in `java-base-starter`.
- Spring Boot projects keep `spring-boot-starter-test`, plus `spring-boot-testcontainers` when they use containers; JUnit, Mockito, AssertJ and Testcontainers versions there are decided by the Spring Boot BOM.
- Put reusable test helpers here only when two or more modules need them.
