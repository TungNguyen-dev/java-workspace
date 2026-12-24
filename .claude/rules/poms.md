---
paths:
  - "**/pom.xml"
---

- Shared build settings and versions live in `modules/java/java-base/java-base-starter/pom.xml`, the parent of the root pom, `java-logging` and `java-testing`; Spring AI and Jackson versions live in `modules/java/java-infra/pom.xml` and are duplicated in `modules/tool/tool-dev-desk/pom.xml`.
- `modules/spring/spring-core`, `modules/spring/spring-boot` and `modules/spring/spring-projects` inherit `spring-boot-starter-parent` (parent pom in `modules/spring/spring-core/pom.xml`) and declare `java-logging` and `java-testing` itself.
- A new dependency between modules requires updating `docs/architecture/overview.md`.
