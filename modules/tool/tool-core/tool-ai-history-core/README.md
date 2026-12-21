# tool-ai-history-core

Reads the history that AI coding tools keep on this machine and turns it into work blocks: when, which tool, which project, what was asked and which files were edited. Used by the `daily-note` skill. Root package: `tungnn.tutor.java.tool.aihistory`.

| Package | Content |
| --- | --- |
| `core.source` | One `HistorySource` per tool and file format |
| `core.aggregate` | Time window, grouping into blocks, redaction |
| `summary` | Optional one line LLM summary per block |
| `render` | Markdown and JSON output |

## Run

```bash
mvn -pl modules/tool/tool-core/tool-ai-history-core -am clean package -DskipTests
cp modules/tool/tool-core/tool-ai-history-core/target/tool-ai-history-core-0.0.1-SNAPSHOT-all.jar tools/bin/
tools/run-jar.sh tool-ai-history-core-0.0.1-SNAPSHOT-all --date 2026-12-08
```

| Option | Default | Meaning |
| --- | --- | --- |
| `--date` | today | One local day, `yyyy-MM-dd` |
| `--since`, `--until` | start and end of today | `HH:mm`, `yyyy-MM-dd` or `yyyy-MM-ddTHH:mm`; not combined with `--date` |
| `--tool` | `all` | `all`, `claude`, `codex`, `copilot` |
| `--project` | all | Substring of the project path |
| `--gap` | `30m` | Idle time that starts a new block (`45m`, `1h`) |
| `--max-prompts` | `5` | Prompts listed per block |
| `--exclude-cwd` | none | Directories to ignore, repeatable or comma separated |
| `--provider`, `--model` | none (no summary) | LLM of the summary, e.g. `claude-chat` and `claude-haiku-5.5`; optional `--effort`, `--temperature` |
| `--format` | `markdown` | `markdown` or `json` |

Exit code: `0` success, `1` the LLM client cannot be created, `2` bad arguments. A failed summary only prints a warning.

## Sources

| Tool | Default location | Override |
| --- | --- | --- |
| Claude Code | `~/.claude/projects` | `AI_HISTORY_CLAUDE_DIR` |
| Codex | `~/.codex/sessions` | `AI_HISTORY_CODEX_DIR` |
| Copilot in VS Code | `Code/User/workspaceStorage` of the OS | `AI_HISTORY_VSCODE_DIR` |
| Copilot in JetBrains | `~/.copilot/jb` (no project information) | `AI_HISTORY_COPILOT_DIR` |

`AI_HISTORY_EXCLUDES` adds to `--exclude-cwd`.

## Behavior

- Only prompts typed by the user and the paths of edited files are read; tool results and model reasoning never reach the output.
- Prompts are cut to 200 characters. Common secret formats are replaced by `[redacted]`; this is pattern matching, so check the output before sharing it.
- With `--provider`, each block's tool, project, branch, shortened prompts and file names are sent to that provider.
- Files edited by sub agents count; their prompts do not.
- Sessions that Codex imported from another tool are skipped, as are programmatic (SDK) Claude runs.
- Edits made through shell commands are not detected.
