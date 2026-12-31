# Domain 7: Security and Safety

Weight 8% according to third-party sites, not checked against the official guide (see the [README](../README.md#exam-domains)). Facts checked against the Claude platform docs on 2026-12-31; recheck them. Samples are in the `security` package.

## Prompt injection (`PromptInjectionSample`)

| Attack | Adversary | Main defences |
| --- | --- | --- |
| Jailbreak or direct injection | The user | Input screening, a system prompt that says how to refuse, rate limits and bans for repeat offenders |
| Indirect injection | Third-party content: email, web page, file, tool result | The list below |

- Put untrusted content only in `tool_result` blocks, never in `system` or in a plain user text block. Your own code can write the `tool_use` and `tool_result` pair for content it fetched itself.
- JSON-encode it, and say in the tool description where it comes from.
- State in `system` that tool content is data, not instructions.
- Keep your own instructions out of tool results.
- Screen content with a small model (`claude-haiku-5-5`) and a boolean schema. Treat a refusal or an incomplete answer as suspicious.
- Red-team with documents that contain injections, and monitor production.

No prompt or screen is a guarantee. Assume an injection can succeed and limit what it can do.

## Guardrails and human approval (`GuardrailSample`)

- Least privilege: declare only the tools this user and task need. Prefer narrow tools (`cancel_order`) to broad ones (`run_sql`).
- Enforce in code, not in the prompt: check the grant again when executing, and validate every argument (`strict: true` checks the shape, not the permission).
- Require a person to confirm destructive or irreversible actions, showing the real arguments. A decline goes back as a `tool_result` with `is_error`.
- Cap the loop, the tokens and the spend.
- Run tools only when `stop_reason` is `tool_use`, and answer all calls of a turn in one user message.
- Check the stop reason for `refusal`; a safety classifier can decline with HTTP 200.
- Keep secrets out of prompts and tool results. Sandbox code execution and restrict network access.

## API keys (`ApiKeySample`)

- Read the key from the environment or a secrets manager. Never put it in source, client-side code, prompts, command-line arguments or committed `.env` files.
- Better than a long-lived key: CLI sign-in (`ant auth login`) on your own machine, Workload Identity Federation on servers and CI.
- Personal and service account keys are tied to an identity; workspace keys are legacy.
- Set an expiration, rotate, and disable or delete a leaked key at once. IP allowlisting (beta) limits where a stolen key works.
- Never log headers or whole requests. Mask what must be shown.
- A browser or mobile app must call your own backend, which holds the key.

## Data handling

- Send only the data the task needs, and redact personal data where you can.
- `claude-opus-5-6` requires 30-day data retention unless the organization is eligible for zero data retention.
