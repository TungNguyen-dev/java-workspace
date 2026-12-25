# plugin-doc-trans

Dev Desk plugin `doc-trans`, using [tool-doc-trans-core](../../../tool-core/tool-doc-trans-core/README.md). Tools: `DocumentTranslateTool` (Word, Excel, PowerPoint, Markdown) and `TextTranslateTool` (plain text), both with an LLM translator chosen through `DEV_DESK_DEFAULT_MODEL` and the provider's `*_API_KEY` / `*_MODEL` variables.

`DOCTRANS_PROMPT_DIR` (directory whose `.md`/`.txt` files are added to the system prompt in file name order) and `DOCTRANS_PROMPT` (inline text) add translation instructions, for example [docs/prompts/doctrans-dongy](../../../../../docs/prompts/doctrans-dongy/dongy.md). Both can also be set in `llm.properties`; a relative directory is resolved against the plugin data directory. The translation memory is keyed by target language and source text only, so changing the instructions does not retranslate cached segments.

## Configuration

All variables are optional and can also be set in `llm.properties`.

| Variable | Default | Meaning |
| --- | --- | --- |
| `DOCTRANS_MAX_CONCURRENCY` | the provider default | Parallel LLM calls, one chunk each |
| `DOCTRANS_MAX_BATCH_UNITS` | set by the document type (currently 20) | Text units per LLM call; `1` disables batching, lower it for local providers |
| `DOCTRANS_MAX_BATCH_CHARS` | set by the document type (currently 3000) | Characters per chunk (each unit also counts about 80 of overhead) |
| `DOCTRANS_PROMPT_DIR`, `DOCTRANS_PROMPT` | none | Extra instructions, see above |
| `DOCTRANS_CLAUDE_SKILL_FILE` | none (the skill is called by name) | Path of a `SKILL.md` passed as system prompt |
| `DOCTRANS_CLAUDE_SKILL_TIMEOUT_SECONDS` | `3600` | Time limit of one skill run |
| `DOCTRANS_CLAUDE_SKILL_MAX_TURNS` | none | Turn limit of one skill run |
