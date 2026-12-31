# Domain 1: Agents and Workflows

Weight 17% according to third-party sites, not checked against the official guide (see the [README](../README.md#exam-domains)). Facts checked against the Claude platform, Claude Code and MCP docs on 2026-12-31. Samples are in the `agent` package.

## Single call, workflow or agent

| Need | Use |
| --- | --- |
| One answer from one prompt | A single call |
| Steps you can list in advance | A workflow: your code decides the path |
| Steps that depend on what the model finds | An agent: the model decides the path |

Start with the simplest option that works. An agent is justified when the task is hard to specify in advance, worth the extra cost and latency, and its errors can be detected and undone.

## Agent loop (`AgentLoopSample`)

1. Send the task and the tools.
2. While `stop_reason` is `tool_use`: append the assistant reply, run every call, append all results in one user message, send again.
3. Stop on anything else.

| Stop condition | Sample outcome |
| --- | --- |
| `end_turn`, `stop_sequence` | `COMPLETED` |
| Turn limit reached | `TURN_LIMIT` (the pending tools are not run) |
| `max_tokens` | `TRUNCATED`; thinking counts toward the limit |
| `refusal` | `REFUSED` |
| `model_context_window_exceeded` | `CONTEXT_FULL` |
| `pause_turn` | Not a stop: send the reply back to continue |

Always bound the loop (turns, and in production also tokens, money or time).

On `claude-opus-5-6` the loop must be append-only: echo each reply unchanged (`response.toParam()`, thinking blocks included) and never edit `system`, `tools` or earlier messages. Thinking is always on and forced `tool_choice` (`any`, `tool`) returns a 400, so use `auto`, strict tools and a clear prompt.

## Workflow patterns (`WorkflowPatternsSample`)

| Pattern | How it works | Use when | Method |
| --- | --- | --- | --- |
| Prompt chaining | Fixed sequence, with a code check between steps | The task splits cleanly into stages | `chain` |
| Routing | Classify, then use a specialised prompt or model | Inputs fall into distinct kinds | `route` |
| Parallelization | Independent calls at once (sectioning, or voting) | Parts do not depend on each other, or you want several opinions | `parallel` |
| Orchestrator-workers | A model plans the subtasks, workers do them, one call combines | The subtasks are not known in advance | `orchestrate` |
| Evaluator-optimizer | Generate, judge against criteria, revise | The criteria are clear and feedback helps | `evaluateAndOptimize` |

## Diagnosing the pattern

| Symptom | Likely fix |
| --- | --- |
| One long prompt does several jobs badly | Chain them |
| Improving one kind of input breaks another | Route |
| Slow because independent work runs one after another | Parallelize |
| A fixed split misses cases | Orchestrator-workers |
| First drafts miss stated criteria | Evaluator-optimizer |
| An agent wanders or repeats itself on a predictable task | Replace it with a workflow |
| A workflow needs more and more branches | Use an agent |
| The agent stops early or loops forever | Check stop conditions, tool error messages and the turn limit |

## Tool runner (`ToolRunnerSample`)

The beta `BetaToolRunner` runs the loop for annotated `Supplier<String>` classes. It derives a strict schema, turns a thrown exception into an `is_error` result and stops at `maxIterations`, so still check the last stop reason. The Java runner uses a message thread (the API keeps the conversation) unless you set `thread(false)`, as the sample does. Write the loop yourself for human approval or your own stop conditions.

## Agent SDK

The Claude Agent SDK is Claude Code as a library: built-in file, shell and web tools, the agent loop, context management, hooks, subagents, permissions and sessions. It is available for **Python and TypeScript only**, so there is no Java sample. From Java, call the Messages API (above), or run the CLI as a subprocess with `claude -p --output-format json`. It is not the tool runner, which only loops over tools you define.

A subagent (Python, from the SDK docs, shortened):

```python
async for message in query(
    prompt="Review the authentication module for security issues",
    options=ClaudeAgentOptions(
        allowed_tools=["Read", "Grep", "Glob", "Agent"],
        agents={
            "code-reviewer": AgentDefinition(
                description="Expert code review specialist.",
                prompt="You are a code review specialist.",
                tools=["Read", "Grep", "Glob"],
            )
        },
    ),
):
    if hasattr(message, "result"):
        print(message.result)
```

A subagent starts with a fresh context and returns only its final message to the parent.

## Hooks

A hook is your code that runs at a fixed point of the agent's life cycle (`PreToolUse`, `PostToolUse`, `UserPromptSubmit`, `Stop`, `SubagentStop`, `PreCompact`, ...). It is deterministic, so use it for rules that must always hold; a prompt only asks.

```python
async def protect_env_files(input_data, tool_use_id, context):
    file_path = input_data["tool_input"].get("file_path", "")
    if file_path.split("/")[-1].lower() == ".env":
        return {
            "hookSpecificOutput": {
                "hookEventName": input_data["hook_event_name"],
                "permissionDecision": "deny",
                "permissionDecisionReason": "Cannot modify .env files",
            }
        }
    return {}

options = ClaudeAgentOptions(
    hooks={"PreToolUse": [HookMatcher(matcher="Write|Edit", hooks=[protect_env_files])]}
)
```

The matcher tests the tool name, not the path, and this example does not stop a shell command from writing the file.
