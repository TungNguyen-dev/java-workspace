---
name: add-llm-provider
description: Add an LLM provider to java-ai. Use when asked to support a new LLM provider or OpenAI-compatible endpoint.
---

1. Read `docs/guides/add-llm-provider.md` and pick case A (OpenAI-compatible) or B (own API).
2. Implement it, adding the API key to part 1 of `.env.example` (name only) and any optional variable this project names to part 2 as `#NAME=default` (no vendor base URLs).
3. Verify: `mvn -pl modules/java/java-infra/java-composite/java-ai -am test`.
4. Update the `java-ai` README (all variables and their defaults) and run the `check-docs` skill.
