# plugin-ai-usage

Dev Desk plugin `ai-usage`: shows usage, balance and cost of AI provider accounts as a table (`AiUsagePlugin`, `AiUsageTool`, package `tungnn.tutor.java.tool.hub.plugin.aiusage`). It builds on [tool-ai-usage-core](../../../tool-core/tool-ai-usage-core/README.md), which runs the providers of [java-ai](../../../../java/java-infra/java-composite/java-ai/README.md#provider-usage) in parallel; a provider without credentials is shown as `NOT_CONFIGURED`, a failing one as `ERROR`, and the others still report.

| Parameter | Content |
| --- | --- |
| `provider` | `all` or one provider id (`anthropic`, `deepseek`, `gemini`) |
| `days` | Look-back window, default 7 (balance is always current) |

Credentials are read from the environment, then from `llm.properties` in the hub data directory or its parent. See the [Provider usage](../../../../java/java-infra/java-composite/java-ai/README.md#provider-usage) section of `java-ai` for the variable names.
