---
paths:
  - "**/pom.xml"
---

- Shared versions live in the root `pom.xml`; Spring AI and Jackson versions live in `modules/java-infra/pom.xml` and are duplicated in `modules/tool-dev-desk/pom.xml`.
- `modules/spring` inherits `spring-boot-starter-parent` and declares `java-logging` and `java-testing` itself.
- A new dependency between modules requires updating `docs/architecture/overview.md`.
