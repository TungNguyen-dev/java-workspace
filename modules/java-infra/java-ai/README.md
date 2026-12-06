# java-ai

LLM chat clients built on Spring AI 2.1 (Spring Boot 4.2 / Spring Framework 7.1), without auto-configuration. Root package: `tungnn.tutor.java.ai`.

| Package | Content |
| --- | --- |
| `client` | `LlmClient`, `SpringAiLlmClient`, `ClaudeCliChatModel` (Claude Code CLI as a chat model) |
| `factory` | One `ChatModel` factory per provider (Anthropic, DeepSeek, Google GenAI, Mistral, Ollama, ...) |
| `config` | `LlmClientProperties`, `LlmEnvConfig`, `LlmSpec`, `ProviderSpec`, `LlmProvider`: provider settings read from the environment |
| `chat` | `TextChat`, `ConfiguredChat`, metering (`MeteredChat`, `ChatUsage`) |
| `chat.cache` | `CachingTextChat`, `FileChatCache`, `CacheMode`: cache of answers per request |

## Configuration

Providers are configured with environment variables such as `<PROVIDER>_API_KEY`, `<PROVIDER>_MODEL`, `<PROVIDER>_BASE_URL` (for example `DEEPSEEK_API_KEY`, `OLLAMA_BASE_URL`, `GEMINI_API_KEY`), or the generic `LLM_BASE_URL`, `LLM_API_KEY`, `LLM_MODEL`. See `dev.env` for the full list of names.

`ChatReply` also carries `finishReason` (`truncated()` / `filtered()`) and `reasoning` (the model's thinking text) when the provider reports them.

Since Spring AI 2.1 the Anthropic provider authenticates with `Authorization: Bearer` instead of `X-Api-Key`, so a proxy set through `ANTHROPIC_BASE_URL` must accept Bearer tokens. Cached tokens are already included in the prompt tokens Spring AI reports, for every provider.

For Claude only, with SDK features such as prompt caching and token counting, see [java-claude-code](../java-claude-code/README.md).
