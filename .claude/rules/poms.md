---
paths:
  - "**/pom.xml"
---

- Shared build settings and versions live in `modules/java/java-base/java-base-starter/pom.xml`, the parent of the root pom, `java-logging` and `java-testing`; the Spring Boot, Spring AI, Jackson and MCP SDK versions are declared only there.
- The `modules/spring` poms cannot read those properties: change the `spring-boot-starter-parent` version in `modules/spring/spring-core/pom.xml` and `spring-ai.version` in `modules/spring/spring-ai-agent/pom.xml` together with them.
- `modules/spring/spring-core`, `modules/spring/spring-boot`, `modules/spring/spring-projects` and `modules/spring/spring-ai-agent` inherit `spring-boot-starter-parent` (parent pom in `modules/spring/spring-core/pom.xml`) and declare `java-logging` and `java-testing` itself.
- A new dependency between modules requires updating `docs/architecture/overview.md`.
