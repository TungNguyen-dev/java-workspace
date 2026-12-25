# java-claude

Runs the Claude Code CLI (`claude -p`) from Java. It uses the Claude Code login, so no API key is needed.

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
| `cli.ClaudeCliMode` | The three CLI modes and their names: `claude-chat`, `claude-session`, `claude-skill` (not provider names of `java-ai`) |
| `cli.ClaudeCliChat` | Chat mode: one-shot `ask` and `stream` |
| `cli.ClaudeCliSession` | Session mode: multi-turn conversation in one CLI session (`send`, `restart`, `close`, static `turn`) |
| `cli.ClaudeCliSkill` | Skill mode: runs a Claude Code skill (`run`, `name`) with `ClaudeCliSkillRequest` |
| `cli.ClaudeCliOptions` | Executable, model, effort, timeout, working directory and max turns |
| `ClaudeException` | Unchecked error of a failed CLI call |

## Usage

```java
var options = ClaudeCliOptions.fromEnv("haiku").withEffort("low");

ClaudeCliResult result = ClaudeCliChat.ask("Answer in one sentence.", "Explain TCP.", options);
```

`cli.ClaudeCliChat.ask(system, user, ClaudeCliOptions)` runs `claude -p` once and returns a `ClaudeCliResult` (text, stop reason, cost, tokens). The call runs in an empty directory with no tools, MCP servers, slash commands or user settings, and fails with `ClaudeException` on a non-zero exit, an error result, truncation at `max_tokens` or a timeout.

## Configuration

`ClaudeCliOptions.fromEnv(model)` takes the model as an argument (no default) and reads these variables (see `.env.example` at the repo root):

| Variable | Purpose |
| --- | --- |
| `CLAUDE_CLI_PATH` | Path of the executable (default `claude`) |
| `CLAUDE_CLI_TIMEOUT_SECONDS` | Timeout of one call (default 600) |
| `CLAUDE_CLI_MAX_TURNS` | Turn limit of one call (no limit by default; a run over the limit fails with `error_max_turns`) |

## Tests

```bash
mvn -pl modules/java/java-infra/java-component/java-claude -am test
```
