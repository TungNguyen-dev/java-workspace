# java-claude-code

Static utilities for calling Claude from Java through the official [Anthropic Java SDK](https://github.com/anthropics/anthropic-sdk-java) (`com.anthropic:anthropic-java`).

`java-ai` wraps many providers through Spring AI. This module is Claude-only and exposes SDK features directly: effort control, prompt caching, typed structured output, token counting, streaming and the tool runner.

## Setup

Requires Java 25. Add the module as a dependency:

```xml
<dependency>
    <groupId>tungnn.tutor.java.infra</groupId>
    <artifactId>java-claude-code</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

Configuration is read from the environment (see `.env.example` at the repo root):

| Variable | Purpose |
| --- | --- |
| `ANTHROPIC_API_KEY` | API key used by `ClaudeClientFactory.create()` |
| `ANTHROPIC_BASE_URL` | Optional endpoint override |

## Classes

Package root: `tungnn.tutor.java.claude`.

| Class | Purpose |
| --- | --- |
| `client.ClaudeClientFactory` | Builds an `AnthropicClient` from the environment, an API key or `ClaudeClientOptions` |
| `config.ChatOptions` | Model (`com.anthropic.models.messages.Model`, default `CLAUDE_OPUS_5_5`), max tokens, system prompt, effort, system-prompt caching |
| `message.ClaudeMessageUtils` | `ask`, `create`, `buildParams`, `extractText`, `requireUsable` |
| `message.ClaudeConversation` | Multi-turn conversation that replays the full assistant content |
| `stream.ClaudeStreamUtils` | Streams text deltas to a callback and returns the full text |
| `structured.ClaudeStructuredUtils` | Maps the response onto a record or POJO |
| `tool.ClaudeToolUtils` | Runs a tool loop over `Supplier<String>` tool classes |
| `token.ClaudeTokenUtils` | Counts input tokens before sending |
| `ClaudeException` | Unchecked error for refusals and truncated responses |
| `cli.ClaudeCliMode` | The three CLI modes and their engine names: `claude-chat`, `claude-session`, `claude-skill` |
| `cli.ClaudeCliChat` | `claude-chat`: one-shot `ask` and `stream` |
| `cli.ClaudeCliSession` | `claude-session`: multi-turn conversation in one CLI session (`send`, `restart`, `close`, static `turn`) |
| `cli.ClaudeCliSkill` | `claude-skill`: runs a Claude Code skill (`run`, `name`) with `ClaudeCliSkillRequest` |

## Usage

```java
var client = ClaudeClientFactory.create();

String answer = ClaudeMessageUtils.ask(client, "What is the capital of France?");

var options = ChatOptions.of(Model.CLAUDE_HAIKU_5_5)
        .withMaxTokens(2_000)
        .withEffort(OutputConfig.Effort.LOW)
        .withSystem("Answer in one sentence.", true);
String short = ClaudeMessageUtils.ask(client, "Explain TCP.", options);
```

Streaming:

```java
ClaudeStreamUtils.stream(client, "Write a haiku", ChatOptions.defaults(), System.out::print);
```

Structured output:

```java
record Capital(String country, String city) {}

Capital capital = ClaudeStructuredUtils.ask(client, "Capital of France?", Capital.class, ChatOptions.defaults());
```

Tools:

```java
public static class GetTemperature implements Supplier<String> {
    @JsonPropertyDescription("City name")
    public String city;

    public String get() {
        return "21 degrees Celsius in " + city;
    }
}

String reply = ClaudeToolUtils.runTools(client, "Temperature in Hanoi?", ChatOptions.defaults(), GetTemperature.class);
```

Token counting and multi-turn:

```java
long tokens = ClaudeTokenUtils.countTokens(client, "Hello", ChatOptions.defaults());

var conversation = new ClaudeConversation(client, ChatOptions.defaults());
conversation.send("My favourite number is 42.");
conversation.send("What is my favourite number?");
```

## Defaults and behaviour

- Models come from the SDK enum `Model`, so any SDK model works (`ChatOptions.of(Model.CLAUDE_OPUS_4_8)` or `ChatOptions.of("<id>")`). Default model is `claude-opus-5-5`, max tokens 16000, effort `HIGH`. Effort is always sent explicitly because the server-side default differs between Claude releases.
- `ClaudeMessageUtils.create` throws `ClaudeException` when the stop reason is `refusal` or `max_tokens`.
- Streaming callers should raise `maxTokens` (`ChatOptions.STREAM_MAX_TOKENS` is 64000) for long outputs.

## Tests

```bash
cd modules/java-infra
mvn -pl java-claude-code test
```

`ClaudeLiveIT` calls the real API (billed, Haiku model) and runs only when `ANTHROPIC_API_KEY` is set. Surefire does not pick up `*IT` classes by default, so name it explicitly:

```bash
ANTHROPIC_API_KEY=... mvn -pl java-claude-code -Dtest=ClaudeLiveIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## Not covered yet

Message batches, the Files API, Managed Agents and server-side refusal fallbacks.

## Claude Code CLI (no API key)

`cli.ClaudeCliChat.ask(system, user, ClaudeCliOptions)` runs `claude -p` once and returns a `ClaudeCliResult` (text, stop reason, cost, tokens). It uses the Claude Code login instead of `ANTHROPIC_API_KEY`. The call runs in an empty directory with no tools, MCP servers, slash commands or user settings, and fails with `ClaudeException` on a non-zero exit, an error result, truncation at `max_tokens` or a timeout.

`ClaudeCliOptions.fromEnv(model)` takes the model as an argument (no default) and reads `CLAUDE_CLI_PATH`, `CLAUDE_CLI_EFFORT` (default `medium`), `CLAUDE_CLI_TIMEOUT_SECONDS` (default 600) and `CLAUDE_CLI_MAX_TURNS` (no limit by default; a run over the limit fails with `error_max_turns`).
