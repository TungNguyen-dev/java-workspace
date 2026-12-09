# spring

- This aggregator inherits `spring-boot-starter-parent`, not the workspace root pom, and sets its own Java, encoding, logging and plugin properties.
- It declares `java-logging` and `java-testing` itself; do not rely on the root pom for them.
- Each `spring-*` module is one runnable demo app; ports and infrastructure are in [README.md](README.md).
