# spring-core

- `pom.xml` here is the shared parent of `spring-core`, `spring-boot`, `spring-projects` and `spring-ai-agent`; it inherits `spring-boot-starter-parent`, not the workspace root pom, and sets its own Java, encoding, logging and plugin properties.
- It declares `java-logging` and `java-testing` itself; do not rely on the root pom for them.
- Each `spring-*` module under the three groups is one runnable demo app; ports and infrastructure are in the README of its group.
