# java-ai

LLM chat clients built on Spring AI 2.1 (Spring Boot 4.2 / Spring Framework 7.1), without auto-configuration. Root package: `tungnn.tutor.java.ai`.

Design and internals (Vietnamese): [docs/subsystems/java-ai.md](../../../docs/subsystems/java-ai.md). Adding a provider: [docs/guides/add-llm-provider.md](../../../docs/guides/add-llm-provider.md).

| Package | Content |
| --- | --- |
| `client` | `LlmClient`, `SpringAiLlmClient`, `ClaudeCliChatModel` (Claude Code CLI as a chat model), `ClaudeCliSessionChat` (multi-turn Claude CLI session with per-turn cost) |
| `factory` | One `ChatModel` factory per provider (Anthropic, DeepSeek, Google GenAI, Mistral, Ollama, ...) |
| `config` | `LlmClientProperties`, `LlmEnvConfig`, `LlmSpec`, `ProviderSpec`, `LlmProvider`: provider settings read from the environment |
| `chat` | `TextChat`, `ConfiguredChat`, metering (`MeteredChat`, `ChatUsage`) |
| `chat.cache` | `CachingTextChat`, `FileChatCache`, `CacheMode`: cache of answers per request |

## Configuration

Providers are configured with environment variables such as `<PROVIDER>_API_KEY`, `<PROVIDER>_MODEL`, `<PROVIDER>_BASE_URL` (for example `DEEPSEEK_API_KEY`, `OLLAMA_BASE_URL`, `GEMINI_API_KEY`), or the generic `LLM_BASE_URL`, `LLM_API_KEY`, `LLM_MODEL`. See `dev.env` for the full list of names.

`ChatReply` also carries `finishReason` (`truncated()` / `filtered()`) and `reasoning` (the model's thinking text) when the provider reports them.

Since Spring AI 2.1 the Anthropic provider authenticates with `Authorization: Bearer` instead of `X-Api-Key`, so a proxy set through `ANTHROPIC_BASE_URL` must accept Bearer tokens. Cached tokens are already included in the prompt tokens Spring AI reports, for every provider.

For Claude only, with SDK features such as prompt caching and token counting, see [java-claude-code](../java-claude-code/README.md).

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
- Tool calling: Java `@Tool` methods work through `ChatClient.tools(...)`. The tool definitions go into the system prompt and the reply is forced into a JSON schema, so Spring AI runs the tools and the CLI built-in tools stay off. Each round is a separate CLI call: the final response (or the `MeteredChatException` of a failed round) reports the cost of the whole loop, so do not add up per-round costs yourself.

Limits: the CLI has no temperature, topP or maxTokens flags (they are ignored), and a request with tools is not streamed incrementally.
