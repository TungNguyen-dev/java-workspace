# plugin-ai-usage

Dev Desk plugin `ai-usage`: shows usage, balance and cost of AI provider accounts as a table (`AiUsagePlugin`, `AiUsageTool`, package `tungnn.tutor.java.tool.hub.plugin.aiusage`). It runs the providers of [java-ai-usage](../../../java-infra/java-ai-usage/README.md) in parallel; a provider without credentials is shown as `NOT_CONFIGURED`, a failing one as `ERROR`, and the others still report.

| Parameter | Content |
| --- | --- |
| `provider` | `all` or one provider id (`anthropic`, `deepseek`, `gemini`) |
| `days` | Look-back window, default 7 (balance is always current) |

Credentials are read from the environment, then from `llm.properties` in the hub data directory or its parent. See the module README of `java-ai-usage` for the variable names.
