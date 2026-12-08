# java-ai-usage

Reads usage, balance and cost of AI APIs from the provider side and merges them into one report. Root package: `tungnn.tutor.java.ai.usage`.

Adding a provider (Vietnamese): [docs/guides/add-usage-provider.md](../../../docs/guides/add-usage-provider.md).

| Package | Content |
| --- | --- |
| `spi` | `UsageProvider` (the SPI), `UsageCapability`, `UsageContext`, `UsageException` |
| `model` | Immutable records: `UsageQuery`, `Money`, `Balance`, `TokenUsage`, `RequestCount`, `CostLine`, `UsageSnapshot` |
| `provider.*` | `AnthropicUsageProvider`, `DeepSeekUsageProvider`, `GeminiUsageProvider` |
| root | `UsageService` (parallel fetch, one failure never fails the report), `UsageReport`, `UsageRowUtils` (flat table rows) |

Providers are discovered with `ServiceLoader` (`META-INF/services/tungnn.tutor.java.ai.usage.spi.UsageProvider`). To add one, implement `UsageProvider` and add its class name to that file.

## Providers

| Id | Data | Environment |
| --- | --- | --- |
| `anthropic` | Tokens and cost per day and model | `ANTHROPIC_ADMIN_KEY` (Admin API key `sk-ant-admin...`, not `ANTHROPIC_API_KEY`), optional `ANTHROPIC_ADMIN_BASE_URL` |
| `deepseek` | Account balance | `DEEPSEEK_API_KEY`, optional `DEEPSEEK_BASE_URL` |
| `gemini` | Request counts and output tokens (Cloud Monitoring), cost (BigQuery billing export) | `GOOGLE_CLOUD_PROJECT`, Application Default Credentials, optional `GEMINI_BILLING_TABLE` (`project.dataset.table`), `GEMINI_BILLING_SERVICE` (default `Gemini API`) |

Notes:
- The two Anthropic report endpoints are marked legacy by Anthropic; paths are constants in `AnthropicUsageProvider`.
- Gemini has no usage API for a plain API key. Request counts come from `serviceruntime.googleapis.com/api/request_count`, tokens from a BETA metric that may be absent; both degrade to a warning. Cost needs the Cloud Billing export to BigQuery, which lags by hours. The billing query gets what is left of the provider timeout minus a 10% margin; if BigQuery is slower, cost is skipped with a warning and requests and tokens are kept.
- DeepSeek only documents [`GET /user/balance`](https://api-docs.deepseek.com/api/get-user-balance): there is no API for daily tokens or cost, so the provider reports `BALANCE` and a warning. Daily figures are on the platform Usage page.
- Values are read from the environment first, then from `llm.properties` through `LlmEnvConfig.lookup()`.

## Tests

Unit tests run against a local HTTP stub with JSON fixtures. `UsageProviderLiveIT` calls the real APIs and is enabled per provider by its environment variable; run it with `mvn -pl modules/java-infra/java-ai-usage verify -Dtest=UsageProviderLiveIT -Dsurefire.failIfNoSpecifiedTests=false` once the keys are set.
