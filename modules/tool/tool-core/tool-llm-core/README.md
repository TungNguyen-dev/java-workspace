# tool-llm-core

The LLM facade of the tool layer: applications choose, configure and chat with an LLM through it instead of importing [java-ai](../../../java/java-infra/java-composite/java-ai/README.md). Root package: `tungnn.tutor.java.tool.llm`.

| Class | Content |
| --- | --- |
| `LlmChoice` | A validated provider, model, effort and temperature |
| `LlmInput` | The same four fields as typed, before validation |
| `LlmCatalogUtils` | Providers, models and efforts for form dropdowns |
| `LlmEnv` | Settings from the environment, Vault and `llm.properties` |
| `LlmCacheMode` | `ON`, `OFF`, `REFRESH` |
| `LlmChatService`, `LlmChat`, `LlmReply` | Single messages and named conversations |
