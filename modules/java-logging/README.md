# java-logging

Resource-only jar holding the shared `log4j2.xml` used by every workspace project. It contains no Java code and no dependencies: add it as a runtime dependency to get the common logging configuration. The Log4j2 backend itself comes from the root pom (`log4j-core`, `log4j-slf4j2-impl`) or from `spring-boot-starter-log4j2` in Spring Boot projects.
