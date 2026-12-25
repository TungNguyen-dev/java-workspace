---
name: add-llm-provider
description: Add an LLM provider to java-ai. Use when asked to support a new LLM provider or OpenAI-compatible endpoint.
---

1. Read `docs/guides/add-llm-provider.md` and pick case A (OpenAI-compatible) or B (own API).
2. Implement it, adding only the variables the user must fill in (the API key) to `.env.example` (names only).
3. Verify: `mvn -pl modules/java/java-infra/java-composite/java-ai -am test`.
4. Update the `java-ai` README (all variables and their defaults) and run the `check-docs` skill.
