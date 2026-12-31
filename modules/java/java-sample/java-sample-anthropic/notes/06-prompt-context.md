# Domain 6: Prompt and Context Engineering

Weight 15% according to third-party sites, not checked against the official guide (see the [README](../README.md#exam-domains)). Facts checked against the Claude platform docs on 2026-12-31; recheck them. Samples are in the `prompt` package.

## Writing and versioning prompts (`PromptTemplateSample`)

- Say what you want, for whom and why. A short role in `system` focuses behaviour and tone.
- XML tags (`<instructions>`, `<context>`, `<examples>`, `<message>`) keep instructions, data and examples apart. The names are your choice; use them consistently.
- Few-shot: 3 to 5 examples that are relevant, diverse and wrapped in `<example>` tags. Claude copies what they have in common, so vary whatever should not be copied.
- With long documents, put them first and the question last; asking for relevant quotes first helps grounding.
- Treat prompts as code: give each release an id, never edit a released one, log the id with every result and compare versions on an evaluation set.
- Put variable input in its own tag and escape it, so it cannot close the tag. This is hygiene, not an injection defence (see [07](07-security-safety.md)).
- Assistant prefill does not work on `claude-opus-5-6`. Use structured outputs or an instruction instead.

## Prompt caching (`PromptCachingSample`)

- A prefix match in the order `tools`, `system`, `messages`. Stable content first; dates, ids and the question after the last breakpoint.
- Explicit breakpoints: `cache_control` on a block. Automatic caching: `cache_control` at the top level, which moves forward as the conversation grows. They can be combined, with at most 4 breakpoints.
- TTL is 5 minutes (write 1.25x the input price) or 1 hour (write 2x). Longer TTLs must come before shorter ones.
- Minimum cacheable prefix on the current models is 512 tokens. A shorter one is not cached and raises no error.
- A breakpoint looks back at most 20 blocks for an earlier entry; long turns may need a second breakpoint.
- Invalidation: a tool change drops everything; a `system` change drops system and messages; `tool_choice`, images and often effort or thinking settings drop messages.
- A cache entry exists only after the first response starts, so do not fire parallel requests on a cold cache.
- Check `cache_read_input_tokens` and `cache_creation_input_tokens`. Prices and token sums are in [05](05-model-selection.md).

## Context windows and long sessions (`ContextWindowSample`)

- The window holds `system`, `tools`, every message (thinking blocks, tool results, documents) and the answer. Cached tokens still count.
- More context is not automatically better: recall degrades as it grows ("context rot").
- Input larger than the window is a 400. If generation reaches the window, the response ends with `model_context_window_exceeded`.
- Measure with `count_tokens`, using the same model, `system` and `tools`.

On `claude-opus-5-6`, a replayed thinking block is valid only if `system`, `tools` and every earlier message are unchanged. Otherwise the request is a 400 by default.

| Need | Do |
| --- | --- |
| Continue a conversation | Append `response.toParam()`; never edit, reorder or filter earlier turns |
| New instruction | Append a `role: "system"` message; leave the top-level `system` alone |
| Summarise in your own code | Start a new conversation from the summary, with no old thinking (the sample does this) |
| Cut old turns | Remove the thinking blocks of the turns you keep (`trim`), and cut rarely, in large steps |
| Clear old tool results | Context editing (beta), not your own rewriting |
| Let the API summarise | Server-side compaction (beta); send the returned block back unchanged |

The summary request replays the history unchanged and appends the instruction. Replace the history only when the summary finished with `end_turn`.

## Structured outputs (`StructuredOutputSample`, `TypedStructuredOutputSample`)

- `output_config.format` with a JSON schema constrains the answer text; `strict: true` on a tool constrains tool input. The Java SDK can also derive the schema from a class.
- Parse only when `stop_reason` is `end_turn`:

| `stop_reason` | What you have |
| --- | --- |
| `max_tokens` | Cut JSON; raise the limit (thinking counts towards it) |
| `refusal` | The refusal wins over the schema |
| `schema_enforcement_failed` | Output does not match; discard it, keep it out of the history, send again, then escalate |

- The schema is not a validator of meaning: string lengths are not enforced, and a required value that the input lacks may be made up (allow `null`). Check in code.
- Changing the format invalidates the prompt cache. It cannot be combined with citations.
- Java, class based: `StructuredOutputConfig` takes both `effort` and `format(Class)`.
- A Java enum becomes a schema `enum` of its constant names (`name()`), and the SDK adds `additionalProperties: false` and `required`.
- `StructuredTextBlock.text()` parses lazily and throws `AnthropicInvalidDataException` on broken JSON or an unknown enum value.
- When streaming, call `MessageAccumulator.message(Class)` only after `message_stop`.

## Citations (`CitationSample`)

- Set `citations.enabled` on `document` blocks; all documents of a request or none.
- The answer is several text blocks, some with `citations`. Plain text is cited by character range (`char_location`), PDF by page, custom content by block index.
- `cited_text` does not count as output tokens. Documents can carry `cache_control`.
- Compared with asking for quotes in the prompt, the pointers are guaranteed to be valid positions in the documents. That does not prove the claim is right.
