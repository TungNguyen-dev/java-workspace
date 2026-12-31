# Domain 5: Model Selection and Optimization

Weight 12% according to third-party sites, not checked against the official guide (see the [README](../README.md#exam-domains)). Facts and prices checked against the Claude platform docs on 2026-12-31; both change, so recheck them. Samples are in the `model` package.

## Choosing a tier (`ModelTierSample`)

| Model | Use for | Input / output, USD per million tokens |
| --- | --- | --- |
| `claude-fable-5-2` | The most demanding reasoning and long-horizon agent work | 8 / 40 |
| `claude-opus-5-6` | The default for most work, long agentic coding | 4 / 20 |
| `claude-sonnet-5-6` | Balance of speed and capability | 2 / 10 |
| `claude-haiku-5-5` | High volume, low latency: classification, extraction, routing | 0.10 / 0.50 up to 100,000 prompt tokens, 0.50 / 2.50 beyond |

Start from quality requirements, measure on your own examples, then lower effort or move to a cheaper tier where quality holds. Compare cost per completed task, not per request.

## Thinking and effort (`EffortSample`)

- `output_config.effort`: `low`, `medium`, `high`, `xhigh`, `max`. The default on `claude-opus-5-6` is `medium`; set it explicitly.
- Thinking is always on for this model (`thinking` omitted or `adaptive`); `disabled` returns a 400. Thinking tokens count towards `max_tokens` and are billed as output, even when their text is hidden.
- Lower effort means fewer tokens and less latency. Changing the top-level effort mid-conversation invalidates the messages cache.

## Parameters only older models accept

Exam material written for earlier models can still mention these. None of them works on `claude-opus-5-6`, and no sample here sends them.

| Parameter | Still accepted by | Use instead |
| --- | --- | --- |
| `temperature`, `top_p`, `top_k` | Older models only (such as Haiku 4.5), and only on API versions before `2026-10-21` | Prompting and effort |
| `thinking: {type: "enabled", budget_tokens: N}` | Haiku 4.5 and older; deprecated on Opus 4.6 and Sonnet 4.6 | Adaptive thinking with effort |
| Forced `tool_choice` (`any` or `tool`) | Not Opus 5.5 or 5.6, Sonnet 5.5 or 5.6, Fable 5.1 or 5.2; accepted by earlier models and Haiku 5.5 | `auto` with a prompt that names the tool, strict tools, or structured outputs |
| Assistant prefill (last message from the assistant) | Models before Claude 4.6 | Structured outputs or system prompt instructions |

## Cost and latency (`TokenCostSample`)

- Count before you send with `POST /v1/messages/count_tokens`, using the same model ID; counts differ between models.
- Prompt caching is a prefix match in the order `tools`, `system`, `messages`: stable content first, changing content last. At most 4 breakpoints.
- Minimum cacheable prefix is 512 tokens on the current models and longer on some older ones. A shorter prefix is silently not cached.
- A 5-minute cache write costs 1.25x the input price and a 1-hour write 2x. A read costs 0.05x on Opus and Sonnet 5.5 and 5.6, 0.025x on Fable 5.1 and 5.2, and 0.1x on most others.
- Total input is `input_tokens + cache_creation_input_tokens + cache_read_input_tokens`. If reads stay at zero, something in the prefix changes on every request.
- Message Batches halve input and output prices and combine with caching.
- Streaming lowers the time to the first token, not the price.

The price table inside `TokenCostSample` is an example for the arithmetic, not a source of truth.
