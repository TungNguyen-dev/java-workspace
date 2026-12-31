# Domain 8: Tools and MCPs

Weight 10% according to third-party sites, not checked against the official guide (see the [README](../README.md#exam-domains)). Facts checked against the Claude platform, Claude Code and MCP docs on 2026-12-31. Samples are in the `tool` and `mcp` packages.

## Tool definitions and results (`ToolUseSample`)

- A tool has a `name`, a `description` and an `input_schema` (JSON Schema). The description is what the model reads to decide: say what the tool does, when to use it, what it returns and what it does not do.
- `strict: true` with `additionalProperties: false` and `required` keeps the input valid against the schema.
- `tool_choice` on `claude-opus-5-6` is `auto` or `none`; `any` and `tool` return a 400. Ask for the tool in the prompt, or use structured outputs when you only need JSON.
- One reply can hold several `tool_use` blocks. Return one `tool_result` per block, all in a single user message, before any text. Independent read-only calls can run in parallel; run calls with side effects in order.
- On failure, return `is_error: true` with a message that says what to do next. Do not drop the call.
- Tool results can carry injected instructions; treat them as untrusted data.

## Shaping tool responses (`ToolResponseShapingSample`)

Every result stays in the context and is paid for again on later turns.

- Return only the fields the model can act on, with meaningful identifiers.
- Filter and paginate on the server side, and say how to get the next page.
- Offer a `concise` or `detailed` choice.
- Write errors that name the valid values.

## MCP

The Model Context Protocol connects applications to tools and data through a standard interface. A **host** runs one **client** per **server**. Servers offer tools (the model decides to call them), resources (data the application reads) and prompts (templates the user picks). Messages are JSON-RPC 2.0.

| Transport | Use |
| --- | --- |
| stdio | The client starts the server as a local process; one message per line, and stdout carries nothing else |
| Streamable HTTP | A remote server used by many clients |

The Messages API MCP connector (beta) reaches only servers given by URL, not stdio servers.

## The stdio server (`McpStdioServerSample`)

It handles `initialize`, `ping`, `tools/list` and `tools/call` by hand; its `main` method calls no API and costs nothing. A protocol problem (unknown method or tool) is a JSON-RPC `error`; a tool that ran and failed is a normal result with `isError: true`, so the model can read it and retry. Notifications get no response.

It speaks revision `2025-11-25`, which starts with the `initialize` handshake. The current revision, `2026-07-28`, drops the handshake: each request carries its protocol version in `_meta` and servers implement `server/discover`. The sample does not implement that revision, so a client must support the handshake-based ones.

To try it in Claude Code, build the classpath as in the [README](../README.md#running), set `MCP_SAMPLE_CLASSPATH` to `target/classes` plus that classpath (absolute paths), and copy [mcp.example.json](../examples/mcp.example.json) to `.mcp.json` in a project of your own. Project-scoped servers must be approved before they run.

## Choosing: tool, MCP, skill, subagent or hook

| Need | Choose | Why |
| --- | --- | --- |
| Your application calls one of its own functions | Tool | Least machinery; you control execution |
| The same integration serves several applications, or one already exists | MCP server | Reusable, standard interface |
| Claude needs instructions, know-how or scripts for a kind of task | Skill | Loaded only when relevant |
| A side task would flood the main context, or needs other tools or instructions | Subagent | Separate context, returns a summary |
| Something must happen, or be blocked, every time | Hook | Deterministic code, not a model decision |

They combine: a skill can tell Claude how to use an MCP tool, a hook can guard it, and a subagent can be limited to it.
