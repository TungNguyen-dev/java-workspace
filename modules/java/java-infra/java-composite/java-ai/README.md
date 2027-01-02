# java-ai

LLM chat clients built on Spring AI 2.1 (Spring Boot 4.2 / Spring Framework 7.1), without auto-configuration. Root package: `tungnn.tutor.java.ai`. Dependencies run one way: `chat` → `client` → `model.factory` → `model` → `config` → `provider` (`config.source` depends on nothing else in the module); `advisor.*` plugs into `client` through `LlmClient.withAdvisors`; `client` and `skill` use `log`, which depends on `advisor.usage`, `model`, `provider` and `java-claude`; apart from `log`, `skill` uses only `config`, `provider` and `java-claude`.

Design and internals (Vietnamese): [docs/subsystems/java-ai.md](../../../../../docs/subsystems/java-ai.md). Adding a provider: [docs/guides/add-llm-provider.md](../../../../../docs/guides/add-llm-provider.md).

| Package | Content |
| --- | --- |
| `provider` | `LlmProvider`, `LlmModel`, `LlmEffort`, `ProviderSpec`, `ProviderExtraKeys`: catalog of providers and models |
| `config` | `LlmClientProperties`, `LlmSettings`, `LlmOptions`: settings of one client |
| `config.source` | `LlmEnvConfig`, `VaultSecretSource`: values read from the environment, Vault and `llm.properties` |
| `chat` | `TextChat`, `ConfiguredChat`, `LlmClientChat` |
| `advisor` | Spring AI advisors that add features around a call without touching the core: `LlmTimingAdvisor`, `AdvisorOrder` |
| `log` | `LlmCallLogUtils`, `LlmCallLoggingChatModel`: one record per LLM call, see [LLM call log](#llm-call-log) |
| `advisor.usage` | `ChatUsageAdvisor`, `ChatUsageListener`, `ChatUsage`, `ChatReply`, `ChatUsageUtils` |
| `usage` | Usage, balance and cost read from the provider side, see [Provider usage](#provider-usage) |
| `chat.session` | `SessionChat`, `SessionUtils`: multi-turn chat on Spring AI Session Memory |
| `client` | `LlmClient`, `SpringAiLlmClient` (per-call `ChatOptions`, call log), `LlmClientUtils` |
| `model` | `ClaudeCliChatModel` (Claude Code CLI as a chat model), `ClaudeCliSessionChatModel` (multi-turn CLI session with per-turn cost, built with `create(settings, env)`), `ChatModelFailure`, `TextChatModel` |
| `model.factory` | One `ChatModel` factory per provider (Anthropic, DeepSeek, Google GenAI, Mistral, Ollama, ...) and `ChatModelUtils` |
| `skill` | Runs a Claude Code skill (provider `claude-cli`) with the skill name as input: `LlmSkillUtils`, `LlmSkillClient`, `LlmSkillRequest`, `LlmSkillResult`, `LlmSkillFailure` |
| `advisor.cache` | `ChatCacheAdvisor`, `FileChatCache`, `CacheMode`: cache of answers per request, attached with `LlmClient.withAdvisors` |

## Configuration

Providers are configured with environment variables such as `<PROVIDER>_API_KEY`, `<PROVIDER>_BASE_URL` (for example `DEEPSEEK_API_KEY`, `OLLAMA_BASE_URL`, `GEMINI_API_KEY`), or the generic `LLM_BASE_URL`, `LLM_API_KEY`. The model is never a provider variable: a tool sets the provider, the model (a key of `LlmModel`, e.g. `deepseek-v4-flash`), an optional effort and an optional temperature separately, with `*_PROVIDER`, `*_MODEL`, `*_EFFORT` and `*_TEMPERATURE` variables or CLI flags. `.env.example` lists the keys to fill in and, as comments, the optional variables this project names; vendor base URLs are only listed below.

| Variable | Default | Meaning |
| --- | --- | --- |
| `OPENAI_BASE_URL` | `https://api.openai.com/v1` | OpenAI endpoint |
| `ANTHROPIC_BASE_URL` | `https://api.anthropic.com` | Anthropic endpoint |
| `DEEPSEEK_BASE_URL` | `https://api.deepseek.com` | DeepSeek endpoint |
| `GEMINI_BASE_URL` | SDK default (`https://generativelanguage.googleapis.com`) | Gemini endpoint |
| `HF_BASE_URL` | `https://router.huggingface.co/v1` | Hugging Face endpoint; the key is `HF_TOKEN`, not `HF_API_KEY` |
| `OLLAMA_BASE_URL` | `http://localhost:11434/v1` | OpenAI-compatible Ollama endpoint (`ollama-openai`) |
| `OLLAMA_NATIVE_BASE_URL` | `http://localhost:11434` | Native Ollama API (`ollama`) |
| `OLLAMA_TOKEN` | none (optional) | Token of the `ollama-openai` endpoint |
| `GOOGLE_CLOUD_PROJECT` | unset | With no `GEMINI_API_KEY`, selects Vertex AI; use one of the two, never both |
| `GOOGLE_CLOUD_LOCATION` | SDK default | Vertex AI location |
| `CLAUDE_CLI_CONCURRENCY` | `2` | Parallel `claude` calls; keep it low for subscription rate limits |
| `CLAUDE_CLI_MAX_TOOL_ROUNDS` | unlimited | Tool rounds per request |
| `LLM_LIVE_TEST` | `false` | `true` enables `LlmClientLiveIT`, which makes billed API calls |

The other OpenAI-compatible providers (`groq`, `openrouter`, ...) read `<PREFIX>_API_KEY` and `<PREFIX>_BASE_URL`; their default URLs are in `LlmProvider`. The `claude-cli` variables are listed in [java-claude](../../java-component/java-claude/README.md#configuration).

`LlmEnvConfig.lookup()` reads each name from the environment, then from HashiCorp Vault when `VAULT_ADDR` is set, then from `llm.properties`. Vault is a KV v2 secret whose keys are the variable names:

| Variable | Default | Meaning |
| --- | --- | --- |
| `VAULT_ADDR` | unset (Vault off) | Vault server, e.g. `http://127.0.0.1:8200` |
| `VAULT_TOKEN` | none | Token sent as `X-Vault-Token` |
| `VAULT_SECRET_PATH` | `secret/java-workspace` | `<kv-v2 mount>/<path>` |
| `VAULT_NAMESPACE` | none | Vault Enterprise namespace |

The secret is read once per `lookup()` call with a 3 second timeout. A failed read falls back to `llm.properties`, and `configHint()` says why. The `VAULT_*` variables themselves come from the environment only.

`ChatReply` also carries `finishReason` (`truncated()` / `filtered()`) and `reasoning` (the model's thinking text) when the provider reports them.

Since Spring AI 2.1 the Anthropic provider authenticates with `Authorization: Bearer` instead of `X-Api-Key`, so a proxy set through `ANTHROPIC_BASE_URL` must accept Bearer tokens. Cached tokens are already included in the prompt tokens Spring AI reports, for every provider.

## LLM call log

Every call made through `LlmClient` and every skill run is logged as one `INFO` record of the logger `tungnn.tutor.java.ai.llm.calls` (`LlmCallLogUtils.LOGGER_NAME`). Where it is written and how to turn it off: [java-logging](../../../java-base/java-logging/README.md#configuration).

A record starts with the metadata (status `OK`, `FAILED` or `CANCELLED`; kind `chat`, `stream` or `skill`; provider, model, options, tool names, message counts, elapsed time, tokens, cost, finish reason, error). The content comes last and is kept verbatim: the system prompt, the messages, the reasoning and the reply, with tool calls and their results. A skill record holds the skill name, model, effort, working directory, cost, tokens and permission denials, then the system prompt, the prompt and the answer.

- The records contain whole prompts and documents. API keys and HTTP headers are not logged; media is reduced to its type.
- Each tool round is its own record. With `claude-cli`, the cost, cache-read and thinking figures of the last round are the totals of the whole loop.
- An answer served by `ChatCacheAdvisor` makes no call and is not logged.
- `LlmClientUtils.of` wraps the `ChatModel`, so `chatModel()` returns the wrapper, not the instance that was passed in. A `TextChatModel` is not wrapped.

## Skills

```java
var client = LlmSkillUtils.create(LlmSettings.of("claude-cli", "claude-opus-5.6", "high", null), System::getenv, "MY_SKILL");
var result = client.run(new LlmSkillRequest("dich-sach-dong-y", "Translate /path/book.md", null, workDir));
```

A skill run is not a chat call, so it does not go through `LlmClient`. The settings are read from `CLAUDE_CLI_PATH`, `<prefix>_TIMEOUT_SECONDS` (default 3600) and `<prefix>_MAX_TURNS`; the effort is `medium` when none is set. A run that stops after it has been paid for throws `LlmSkillFailure`, which keeps the partial result.

## Session memory

Multi-turn conversations use Spring AI Session Memory. `ChatMemory` is deprecated in Spring AI 2.1 and is not used here.

```java
var service = SessionUtils.inMemoryService();
var chat = SessionUtils.chat(client, service, SessionUtils.newSessionId());
chat.chat("My name is Tung");
chat.chat("What is my name?");   // the earlier turn is sent along
```

- `SessionUtils.windowAdvisors(service, maxTurns, keepTurns)` compacts the history to the last `keepTurns` turns once it passes `maxTurns`.
- `SessionUtils.summarizingAdvisors(...)` summarises the older turns with a `ChatModel` instead of dropping them.
- `SessionUtils.service(repository)` accepts any `SessionRepository`, for example a JDBC one from `spring-ai-session-jdbc`.
- The system prompt is sent with every turn and is not stored in the session.

| ChatMemory | Session memory |
| --- | --- |
| `MessageChatMemoryAdvisor` | `SessionAdvisors` |
| `MessageWindowChatMemory` | compaction, `EventFilter.lastN` |
| `ChatMemoryRepository` | `SessionRepository` |

## Claude Code CLI provider

`LlmProvider.CLAUDE_CLI` runs `claude -p` and behaves like any other `ChatClient`:

- Multi-turn: the whole history of the `Prompt` is sent as a transcript, so `SessionChat` and any memory advisor work. Each call is still a separate process.
- Streaming: `LlmClient.stream` reads `stream-json` and emits text deltas as they arrive.
- Per-request options: `ClaudeCliChatOptions.builder().model("haiku").effort("low").timeout(...)` overrides the defaults for one call.
- Tool calling: Java `@Tool` methods work through `ChatClient.tools(...)`. The tool definitions go into the system prompt and the reply is forced into a JSON schema, so Spring AI runs the tools and the CLI built-in tools stay off. Each round is a separate CLI call: the final response (or the `ChatModelFailure` of a failed round) reports the cost of the whole loop, so do not add up per-round costs yourself.
- Tool round limit: Spring AI's tool loop has no limit of its own. `CLAUDE_CLI_MAX_TOOL_ROUNDS` (or `ClaudeCliChatOptions.builder().maxToolRounds(n)` per request) caps it: once a reply asks for round `n + 1`, the call fails with a `ChatModelFailure` whose cause is `ToolRoundLimitException` and whose partial response holds the cost of every round. Unset means unlimited.

Limits: the CLI has no temperature, topP or maxTokens flags (they are ignored), and a request with tools is not streamed incrementally.

## Provider usage

Package `tungnn.tutor.java.ai.usage` reads usage, balance and cost of AI APIs from the provider side and merges them into one report. The table rows and the command line app are in [tool-ai-usage-core](../../../../tool/tool-core/tool-ai-usage-core/README.md). Adding a provider (Vietnamese): [docs/guides/add-usage-provider.md](../../../../../docs/guides/add-usage-provider.md).

| Package | Content |
| --- | --- |
| `usage.spi` | `UsageProvider` (the SPI), `UsageCapability`, `UsageContext`, `UsageException` |
| `usage.model` | Immutable records: `UsageQuery`, `Money`, `Balance`, `TokenUsage`, `RequestCount`, `CostLine`, `UsageSnapshot` |
| `usage.provider.*` | `AnthropicUsageProvider`, `DeepSeekUsageProvider`, `GeminiUsageProvider` |
| `usage` | `UsageService` (parallel fetch, one failure never fails the report), `UsageReport`, `ProviderResult` |

Providers are discovered with `ServiceLoader` (`META-INF/services/tungnn.tutor.java.ai.usage.spi.UsageProvider`). To add one, implement `UsageProvider` and add its class name to that file.

| Id | Data | Environment |
| --- | --- | --- |
| `anthropic` | Tokens and cost per day and model | `ANTHROPIC_ADMIN_KEY` (Admin API key `sk-ant-admin...`, not `ANTHROPIC_API_KEY`), optional `ANTHROPIC_ADMIN_BASE_URL` (default `https://api.anthropic.com`, only to point the report at a test stub) |
| `deepseek` | Account balance | `DEEPSEEK_API_KEY`, optional `DEEPSEEK_BASE_URL` |
| `gemini` | Request counts and output tokens (Cloud Monitoring), cost (BigQuery billing export) | `GOOGLE_CLOUD_PROJECT`, Application Default Credentials, optional `GEMINI_BILLING_TABLE` (`project.dataset.table`), `GEMINI_BILLING_SERVICE` (default `Gemini API`, the service name in the billing export), `GEMINI_MONITORING_BASE_URL` (default `https://monitoring.googleapis.com`) and `GEMINI_BIGQUERY_BASE_URL` (default `https://bigquery.googleapis.com`), both only to point the report at a test stub |

Notes:
- The two Anthropic report endpoints are marked legacy by Anthropic; paths are constants in `AnthropicUsageProvider`.
- Gemini has no usage API for a plain API key. Request counts come from `serviceruntime.googleapis.com/api/request_count`, tokens from a BETA metric that may be absent; both degrade to a warning. Cost needs the Cloud Billing export to BigQuery, which lags by hours. The billing query gets what is left of the provider timeout minus a 10% margin; if BigQuery is slower, cost is skipped with a warning and requests and tokens are kept. Monitoring and billing both use the same UTC-day window, widened to whole days around `--days`, so a day's cost lines up with its requests and tokens.
- DeepSeek only documents [`GET /user/balance`](https://api-docs.deepseek.com/api/get-user-balance): there is no API for daily tokens or cost, so the provider reports `BALANCE` and a warning. Daily figures are on the platform Usage page.
- Values are read from the environment first, then from `llm.properties` through `LlmEnvConfig.lookup()`.

Tests: unit tests run against a local HTTP stub with JSON fixtures. `UsageProviderLiveIT` calls the real APIs and is enabled per provider by its environment variable; run it with `mvn -pl modules/java/java-infra/java-composite/java-ai verify -Dtest=UsageProviderLiveIT -Dsurefire.failIfNoSpecifiedTests=false` once the keys are set.
