# java-logging

The logging stack of the workspace: the Log4j2 backend (`log4j-core`, `log4j-slf4j2-impl`) and the shared `log4j2.xml`. It contains no Java code. Adding it as a runtime dependency is enough to get working logging.

The root pom adds it as `optional`, so libraries do not pass it on. An executable Spring Boot module that inherits the root pom must redeclare it with `<optional>false</optional>`, otherwise the repackaged jar leaves it out.

## Configuration

Both variables are optional and are read by Log4j itself.

| Variable | Default | Meaning |
| --- | --- | --- |
| `LOG4J_DEBUG` | off | Set to `true` to print the internal status messages of Log4j |
| `LOG4J_CONFIGURATION_FILE` | the shared `log4j2.xml` on the classpath | Another config file. Leave it unset rather than empty |
