# Domain 4: Eval, Testing and Debugging

Weight 10% according to third-party sites, not checked against the official guide (see the [README](../README.md#exam-domains)). Facts checked against the Claude platform docs on 2026-12-31. Samples are in the `eval` package.

## Success criteria and datasets

- Define success before tuning the prompt: specific, measurable, achievable and relevant, for example "95% of tickets get the right priority". Most applications need several criteria (accuracy, tone, safety, latency, cost).
- Build the dataset from the real task mix, including edge cases: irrelevant or missing input, very long input, hostile input, and questions the model cannot answer.
- Many automatically graded cases beat a few hand-graded ones.
- Keep a held-out set that you do not tune against, and rerun the evals after every prompt or model change.
- Model output varies between runs, so run a case more than once before trusting a small difference.

## Grading (`EvalHarnessSample`)

Pick the fastest, most reliable method that can judge the criterion.

| Method | Good for | Trade-off |
| --- | --- | --- |
| Code | Exact match, required phrases, length, valid JSON | Fast and cheap, no nuance |
| LLM judge | Tone, faithfulness, completeness | Scales, but must be checked against human labels |
| Human | Ambiguous or high-stakes cases | Best quality, slow and expensive |

- Give the judge a detailed rubric and a fixed verdict (pass or fail, or a 1 to 5 scale), let it reason first, and prefer a different model from the one being tested.
- The answer under test is untrusted input to the judge: mark it off and say it is data, not instructions.
- The sample reads `src/main/resources/eval/dataset.jsonl`, runs the free code checks first, calls the judge only for answers that pass them, and reports the pass rate.
- It counts a truncated or refused answer, an unreadable verdict and an API error as not passed, but labels each one, so that a broken harness is not mistaken for a bad prompt.
- Evals nobody waits for can go through the [Batch API](02-applications-integration.md#message-batches-batchsample) at half the price.

## Diagnosing failures (`FailureDiagnosisSample`)

| Symptom | Check | Typical fix |
| --- | --- | --- |
| Answer cut off | `stop_reason: max_tokens`, `usage.output_tokens` | Raise `max_tokens` (thinking counts too) or lower effort |
| Empty or declined answer | `stop_reason: refusal`, `stop_details.category` | Rephrase, or fall back to another model |
| Output does not parse | `schema_enforcement_failed`, or your own validation | Discard it and retry; compare enum values ignoring case |
| Tool call fails | The exception or invalid input in your tool | Return `tool_result` with `is_error: true` and a message the model can act on |
| HTTP error | Status, error `type`, request id | See [HTTP errors and retries](02-applications-integration.md#http-errors-and-retries-errorhandlingsample) |

- Check `stop_reason` before reading content or running tools. The [stop reason table](02-applications-integration.md#stop-reasons-errorhandlingsample) lists all values.
- Every `tool_use` needs a `tool_result` in the next user message, failed ones included; send the assistant turn back unchanged, thinking blocks included.
- Log the request id (`request-id` response header) for successes too: a wrong answer arrives with HTTP 200. In Java it is `requestId()` on `AnthropicServiceException` and on the response from `withRawResponse()`.
- Log `usage` and latency as well, to catch cost and speed regressions.

## Testing without the API

The tests of this module stub the HTTP server and replay fixtures, so they check the request sent and the handling of each response without a key or cost. They cannot tell whether a prompt is good; that is what evals against the real model are for.
