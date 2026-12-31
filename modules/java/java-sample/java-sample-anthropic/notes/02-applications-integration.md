# Domain 2: Applications and Integration

Weight 20% according to third-party sites, not checked against the official guide (see the [README](../README.md#exam-domains)). Facts checked against the Claude platform docs on 2026-12-31. Samples are in the `messages` package.

## Messages API basics (`BasicMessageSample`)

- One endpoint, `POST /v1/messages`. `model`, `max_tokens` and `messages` are required; `system` carries standing instructions.
- A response holds a list of content blocks (`text`, `thinking`, `tool_use`, ...). Select by type: on models with thinking always on, the first block can be a `thinking` block with empty text.
- `usage` reports input, output, cache write and cache read tokens.

## Multi-turn conversations (`MultiTurnSample`)

- The API is stateless. Every request resends the whole history, so input cost grows with each turn.
- Append the assistant turn as received, thinking blocks included. On `claude-opus-5-6`, editing earlier turns, `system` or `tools` while replaying thinking blocks returns a 400 by default.

## Streaming (`StreamingSample`)

- Server-sent events: `message_start`, then per block `content_block_start`, `content_block_delta`, `content_block_stop`, then `message_delta` (stop reason, final output tokens) and `message_stop`.
- `MessageAccumulator` rebuilds the final `Message` from the events.
- `stop_reason` arrives in `message_delta`; `accumulator.message()` and `message(Class)` work only after `message_stop`.
- Stream long inputs or outputs: large `max_tokens` without streaming risks HTTP timeouts.
- An error can arrive after HTTP 200 as an `error` event (`SseException`). The SDK does not retry it.

## Stop reasons (`ErrorHandlingSample`)

| `stop_reason` | Meaning | Typical handling |
| --- | --- | --- |
| `end_turn` | Finished | Use the answer |
| `max_tokens` | Hit your output limit (thinking counts too) | Raise the limit or continue; do not treat as complete |
| `stop_sequence` | Emitted one of `stop_sequences` | Read which one |
| `tool_use` | Wants a tool | Run it and send `tool_result` |
| `pause_turn` | Server tool loop paused | Send the response back to continue |
| `refusal` | A safety classifier declined (HTTP 200) | Read `stop_details.category`; change the request or fall back to another model |
| `model_context_window_exceeded` | Context window full | Compact, trim or split |
| `schema_enforcement_failed` | Structured output did not match the schema | Do not parse it; retry or report |

Check the stop reason before reading content. The sample does not configure fallbacks; server-side `fallbacks` (beta) can retry a refused request on another model.

## HTTP errors and retries (`ErrorHandlingSample`)

| Status | Type | Java exception | Retried by the SDK |
| --- | --- | --- | --- |
| 400 | `invalid_request_error` | `BadRequestException` | No |
| 401 | `authentication_error` | `UnauthorizedException` | No |
| 403 | `permission_error` | `PermissionDeniedException` | No |
| 404 | `not_found_error` | `NotFoundException` | No |
| 413 | `request_too_large` | `ContentTooLargeException` | No |
| 429 | `rate_limit_error` | `RateLimitException` | Yes |
| 500 | `api_error` | `InternalServerException` | Yes |
| 529 | `overloaded_error` | `OverloadedException` (a subclass of `InternalServerException`) | Yes |

- Catch the narrowest class first, then `AnthropicServiceException`, then `AnthropicIoException` (connection failure or timeout).
- The SDK retries twice by default, with exponential backoff, and honours `retry-after` and `x-should-retry`. It also retries 408, 409 and connection errors. Tune `maxRetries` and `timeout` rather than writing your own loop.
- 429 means you hit your limit (or a spend cap, which has no `retry-after` and keeps failing); 529 means the API is overloaded for everyone.
- Log the `request-id` for support.

## Message Batches (`BatchSample`)

- Asynchronous processing at 50% of the standard price. Up to 100,000 requests or 256 MB per batch.
- Most batches end within an hour, at most 24 hours; results are kept for 29 days.
- Poll `processing_status` until `ended`, then stream the results.
- Results come in any order: match them by `custom_id`. Each one is `succeeded`, `errored`, `canceled` or `expired`.
- Use it for work nobody is waiting on: evaluations, bulk classification, backfills.
