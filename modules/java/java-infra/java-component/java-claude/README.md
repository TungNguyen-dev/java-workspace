# java-claude

Runs the Claude Code CLI (`claude -p`) from Java. It uses the Claude Code login, so no API key is needed; see [Authentication](#authentication).

API calls to Claude and other providers go through [java-ai](../../java-composite/java-ai/README.md), which also wraps this module as the `claude-cli` provider, its session model and its skill runner.

## Setup

Requires Java 25 and the `claude` executable, logged in once. Add the module as a dependency:

```xml
<dependency>
    <groupId>tungnn.tutor.java.infra</groupId>
    <artifactId>java-claude</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

## Classes

Package root: `tungnn.tutor.java.claude`.

| Class | Purpose |
| --- | --- |
| `cli.ClaudeCliChat` | Chat mode: one-shot `ask` and `stream` |
| `cli.ClaudeCliSession` | Session mode: multi-turn conversation in one CLI session (`send`, `restart`, `close`, static `turn`) |
| `cli.ClaudeCliSkill` | Skill mode: runs a Claude Code skill (`run`, `name`) with `ClaudeCliSkillRequest` |
| `cli.ClaudeCliOptions` | Executable, model name, effort, timeout, working directory and max turns, read with `fromEnv` or `fromSkillEnv` |
| `cli.ClaudeCliResult` | Text, stop reason, cost and tokens of one call; `sum` adds up the cost and tokens of two rounds |
| `cli.ClaudeCliException` | Unchecked error of a failed CLI call |
| `cli.ClaudeCliFailure` | A `ClaudeCliException` of a call that reported its usage, kept in `partialResult` |

## Usage

```java
var options = ClaudeCliOptions.fromEnv("haiku").withEffort("low");

ClaudeCliResult result = ClaudeCliChat.ask("Answer in one sentence.", "Explain TCP.", options);
```

`cli.ClaudeCliChat.ask(system, user, ClaudeCliOptions)` runs `claude -p` once and returns a `ClaudeCliResult` (text, stop reason, cost, tokens). The call runs in an empty directory with no tools, MCP servers, slash commands or user settings, and fails with `ClaudeCliException` on a non-zero exit, an error result, truncation at `max_tokens` or a timeout.

## Authentication

Every call removes these variables from the environment of the `claude` process. The Java process keeps them, and [java-ai](../../java-composite/java-ai/README.md) uses them for API calls.

| Removed variable | Why |
| --- | --- |
| `ANTHROPIC_API_KEY` | `claude -p` uses it instead of the login whenever it is set |
| `ANTHROPIC_AUTH_TOKEN` | Claude Code ranks it above the login |
| `ANTHROPIC_BASE_URL` | It would send the `claude` calls to the endpoint meant for API calls |

A proxy or gateway for `claude` therefore cannot be set through these variables of the Java process.

Nothing else is removed. According to the [authentication precedence](https://code.claude.com/docs/en/authentication#authentication-precedence) of Claude Code, these still take the place of the `/login` subscription when set:

- `CLAUDE_CODE_USE_BEDROCK`, `CLAUDE_CODE_USE_VERTEX`, `CLAUDE_CODE_USE_FOUNDRY` (cloud provider)
- the `apiKeyHelper` setting (skill runs load the user settings)
- `CLAUDE_CODE_OAUTH_TOKEN` (a subscription token, possibly of another account)
- `ANTHROPIC_PROFILE` and the workload identity federation variables

## Configuration

`ClaudeCliOptions.fromEnv(model)` takes the model name as a `String` argument (no default) and reads these variables (see `.env.example` at the repo root):

| Variable | Purpose |
| --- | --- |
| `CLAUDE_CLI_PATH` | Path of the executable (default `claude`) |
| `CLAUDE_CLI_TIMEOUT_SECONDS` | Timeout of one call (default 600) |
| `CLAUDE_CLI_MAX_TURNS` | Turn limit of one call (no limit by default; a run over the limit fails with `error_max_turns`) |

A skill run is read with `ClaudeCliOptions.fromSkillEnv(env, model, prefix)`: its timeout is `<prefix>_TIMEOUT_SECONDS` (default 3600) and its turn limit `<prefix>_MAX_TURNS`; `CLAUDE_CLI_MAX_TURNS` does not apply to it.

## Tests

```bash
mvn -pl modules/java/java-infra/java-component/java-claude -am test
```
