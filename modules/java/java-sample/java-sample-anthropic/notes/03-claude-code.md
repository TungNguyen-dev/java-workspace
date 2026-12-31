# Domain 3: Claude Code

Weight 8% according to third-party sites, not checked against the official guide (see the [README](../README.md#exam-domains)). Facts checked against <https://code.claude.com/docs> on 2026-12-31. This domain has no Java sample; the files are in [examples/claude-code](../examples/claude-code/).

## Using the examples

The files are named `*.example.*` so that Claude Code does not load them from this repository. To try them, copy them into a scratch project under these names:

| Example | Copy to |
| --- | --- |
| `CLAUDE.example.md` | `CLAUDE.md` or `.claude/CLAUDE.md` |
| `settings.example.json` | `.claude/settings.json` |
| `hooks/block-env-access.example.sh` | `.claude/hooks/block-env-access.sh` (keep it executable; needs `jq`) |
| `skills/sample-skill/SKILL.example.md` | `.claude/skills/sample-skill/SKILL.md` |
| `agents/reviewer.example.md` | `.claude/agents/reviewer.md` |
| `commands/*.example.md` | `.claude/commands/<name>.md` |

## CLAUDE.md and rules

| Scope | Location |
| --- | --- |
| Managed policy | System directory, deployed by the organization |
| User | `~/.claude/CLAUDE.md` |
| Project | `./CLAUDE.md` or `./.claude/CLAUDE.md`, committed |
| Local | `./CLAUDE.local.md`, not committed |

- Files in the working directory and above load at launch and are concatenated, not overridden. Files in subdirectories load when Claude works with files there.
- `@path` imports another file, up to four hops. Imported text still costs context.
- `.claude/rules/*.md` splits instructions by topic; a `paths` frontmatter field loads a rule only for matching files.
- Keep each file short (target under 200 lines) and concrete enough to verify.
- Instructions are context, not enforcement. Use permissions or hooks when something must never happen.

## Settings and permissions

- Precedence, highest first: managed, command line, project local (`.claude/settings.local.json`), shared project (`.claude/settings.json`), user (`~/.claude/settings.json`). Lists such as `permissions.allow` are merged.
- Rules are evaluated `deny`, then `ask`, then `allow`; the first match wins, however specific a later rule is.
- Rule forms: `Bash(git diff *)`, `Read(*.env)`, `WebFetch(domain:example.com)`, `mcp__server__tool`.
- A Bash rule matches command text, so `/usr/bin/curl` or `sh -c '...'` slips past `Bash(curl *)`. Use sandboxing for a real boundary.
- Permission modes: `default`, `acceptEdits`, `plan`, `auto`, `dontAsk`, `bypassPermissions`. Plan mode is for exploring and agreeing on an approach before changes.

## Hooks

- Deterministic actions at lifecycle events, such as `SessionStart`, `UserPromptSubmit`, `PreToolUse`, `PostToolUse` and `Stop`.
- Configured per event: a `matcher` (tool name or regex) and a list of handlers. Handler types include `command`, `http`, `mcp_tool`, `prompt` and `agent`.
- A command hook gets JSON on stdin (`tool_name`, `tool_input`, `cwd`, ...).
- Exit 0 means success (optional JSON on stdout, such as `permissionDecision: "deny"`); exit 2 blocks and stderr is the reason; any other code is a non-blocking error and the action proceeds.
- `PostToolUse` cannot undo a tool that already ran.

## Skills, commands and subagents

| Need | Use | Context |
| --- | --- | --- |
| Facts and rules for every session | `CLAUDE.md` | Always loaded |
| A procedure or reference needed sometimes | Skill | Description always listed; body loads when used |
| A side task with verbose output | Subagent | Fresh context window; only the final answer returns |
| Something that must happen every time | Hook | Runs outside the model |

- A skill is a directory with `SKILL.md`. Its `description` decides when Claude picks it up, so say what it does and when to use it.
- Custom commands have been merged into skills: `.claude/commands/x.md` still works and gives `/x`; a skill with the same name wins.
- `$ARGUMENTS` inserts what follows the command. A line with `!` and a command in backticks inserts that command's output before Claude reads the prompt.
- `disable-model-invocation: true` leaves a command with side effects to the user. `allowed-tools` pre-approves tools for that turn; it does not restrict the others.
- A subagent needs `name` and `description`; limit it with `tools`, and choose `model`. It does not see the main conversation.

## MCP servers

| Scope | Stored in | Shared |
| --- | --- | --- |
| Local (default) | `~/.claude.json` | No |
| Project | `.mcp.json` | Yes, committed |
| User | `~/.claude.json` | No |

Add one with `claude mcp add --scope <scope> ...`. Interactive sessions ask before using servers from `.mcp.json`. Reference secrets as `${VAR}` instead of writing them in the file.

## Headless use in CI

- `claude -p "<prompt>"` runs without a terminal; exit code 0 means success.
- `--output-format json` returns the result and metadata; check `is_error` before using `result`. Add `--json-schema` for a `structured_output` field.
- Pre-approve only what the job needs with `--allowedTools`, or use `--permission-mode dontAsk` so anything else is denied.
- `--bare` skips discovery of hooks, skills, MCP servers and `CLAUDE.md`, and needs an API key or `apiKeyHelper`.
- Without `--bare`, `claude -p` runs the project's hooks and connects its `.mcp.json` servers without asking, so do not run it that way on untrusted code.
