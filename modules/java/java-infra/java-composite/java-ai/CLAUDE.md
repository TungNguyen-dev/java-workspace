# java-ai

- `LlmProvider` constants are `SNAKE_CASE`; CLI and config names are `kebab-case` via `LlmProvider.cliName()`.
- Spring AI and Jackson versions are declared in `modules/java/java-infra/pom.xml` and duplicated in `modules/tool/tool-dev-desk/pom.xml`; change both when upgrading.
- Unit tests use `StubServer` and `FixtureUtils` from `java-testing`; tests needing real keys are `*LiveIT`.

Details: [docs/subsystems/java-ai.md](../../../../../docs/subsystems/java-ai.md), [docs/guides/add-llm-provider.md](../../../../../docs/guides/add-llm-provider.md).
