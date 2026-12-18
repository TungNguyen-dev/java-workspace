# java-workspace

A multi-module Maven workspace: Java learning samples (core language, design patterns, algorithms), infrastructure wrappers (AI, AWS, Selenium, documents, ...) and a set of personal tools built on them, including the Dev Desk plugin web UI.

## Requirements

- JDK 25
- Maven
- `dev.env` at the repo root for API keys and tool settings (variable names only are committed; never commit real keys)

```bash
mvn clean install -DskipTests
```

## Modules

| Module | Content | README |
| --- | --- | --- |
| `modules/java-logging` | Shared `log4j2.xml` | [README](modules/java-logging/README.md) |
| `modules/java-core` | Language samples, utilities, design patterns, algorithms, architecture | [README](modules/java-core/README.md) |
| `modules/java-infra` | Wrappers over third-party libraries and services (AI, AWS, Docker, Kafka, Selenium, documents, ...) | [README](modules/java-infra/README.md) |
| `modules/java-benchmark` | JMH benchmarks | [README](modules/java-benchmark/README.md) |
| `modules/tool-core` | Core libraries and workflows of the tools: citation check, crawler, translation, TCM textbook translation, finance, todo, AI usage | [README](modules/tool-core/README.md) |
| `modules/spring-core` | Shared Spring Boot parent pom and Spring Framework demos (web, webflux, websocket, aop, validation, scheduling, cache, http client) | [README](modules/spring-core/README.md) |
| `modules/spring-boot` | Spring Boot demos (minimal app, actuator) | [README](modules/spring-boot/README.md) |
| `modules/spring-projects` | Demos of Spring projects (data, security, batch, integration, Kafka, AMQP, Vault) | [README](modules/spring-projects/README.md) |
| `modules/tool-dev-desk` | Web UI that generates forms for tool plugins, plus plugins and pipelines | [README](modules/tool-dev-desk/README.md) |

Other folders: `tools/` holds the run and packaging scripts, `storage/` the local input and output of the tools, `docs/` the technical docs (Vietnamese): architecture, guides, subsystems and design decisions, see [docs/README.md](docs/README.md).

## Applications

| Application | What it does | Details |
| --- | --- | --- |
| Dev Desk (`tool-dev-desk-app`) | Web UI at http://127.0.0.1:8080 hosting the plugins: Base64, Citation Checker, Web Crawler, document converter, document translation, TCM textbook translation, text correction, price comparison | [tool-dev-desk](modules/tool-dev-desk/README.md) |
| `tool-doc-trans-tcm-core` | CLI that corrects, translates and refines Traditional Chinese Medicine documents | [README](modules/tool-core/tool-doc-trans-tcm-core/README.md) |
| `tool-citation-check-core` | CLI that checks citations against the reference list and online sources | [README](modules/tool-core/tool-citation-check-core/README.md) |
| `tool-ai-usage-core` | CLI that reports usage, balance and cost of AI provider accounts | [README](modules/tool-core/tool-ai-usage-core/README.md) |
| `tool-ai-history-core` | CLI that turns the local history of AI coding tools into work blocks | [README](modules/tool-core/tool-ai-history-core/README.md) |
| `tool-todo-core` | CLI for Obsidian Tasks style todos | [README](modules/tool-core/tool-todo-core/README.md) |
| `tool-finance-sync-core` | CLI that syncs personal finance transactions | [README](modules/tool-core/tool-finance-sync-core/README.md) |
| `tool-price-compare-core` | CLI that finds a product by name on several shops and compares the final price | [README](modules/tool-core/tool-price-compare-core/README.md) |

## LLM models

Every place that picks an LLM (CLI `--llm`, the `model` fields of Dev Desk plugins, `TCM_LLM_*`, `FINANCE_LLM_MODEL`, ...) takes one model key from the enum `LlmModel` (`modules/java-infra/java-ai`), with the version in the key: `<model-key>[/<skill>][@<effort>]`, e.g. `deepseek-v4-flash`, `claude-chat-sonnet-5.5`, `anthropic-opus-5.5`. The provider, the model id and the Claude CLI settings are resolved inside `java-ai`; a tool never sees them. `provider:model` is rejected. The effort (`low`, `medium`, `high`, `xhigh`, `max`) is written after `@` and only the `claude-*` keys take it, e.g. `claude-chat-opus-5.5@high`; without it the effort is `CLAUDE_CLI_EFFORT` (`medium` by default). The skill is written after `/` and only `claude-skill-*` keys take it. A model that is not in `LlmModel` has to be added there first. Details: [docs/subsystems/java-ai.md](docs/subsystems/java-ai.md).

### Providers behind the keys (`java-ai`)

| Provider | Backend | Credentials in `dev.env` | Model key |
| --- | --- | --- | --- |
| `claude-chat` | `claude -p` command line, uses the Claude Code login, no API key | `CLAUDE_CLI_PATH`, `CLAUDE_CLI_EFFORT` (fallback effort), `CLAUDE_CLI_TIMEOUT_SECONDS`, `CLAUDE_CLI_MAX_TURNS` | `claude-chat-sonnet-5.5` |
| `anthropic` | Anthropic API | `ANTHROPIC_API_KEY`, `ANTHROPIC_BASE_URL` | `anthropic-sonnet-5.5` |
| `openai` | OpenAI API | `OPENAI_API_KEY`, `OPENAI_BASE_URL` | none yet, add an `LlmModel` constant |
| `google-genai` (`gemini`, `google`) | Gemini API, or Vertex AI when only `GOOGLE_CLOUD_PROJECT` is set | `GEMINI_API_KEY`, `GEMINI_BASE_URL` | `gemini-3.6-flash` |
| `deepseek` | DeepSeek API | `DEEPSEEK_API_KEY`, `DEEPSEEK_BASE_URL` | `deepseek-v4-flash` |
| `mistral-ai` (`mistral`) | Mistral API | `MISTRAL_AI_API_KEY`, `MISTRAL_AI_BASE_URL` | none yet |
| `bedrock-converse` (`bedrock`) | AWS Bedrock Converse | AWS credentials, `AWS_REGION` | none yet |
| `ollama` | Ollama native API | `OLLAMA_NATIVE_BASE_URL` (default `http://localhost:11434`) | `ollama-qwen3-4b` |
| `ollama-openai`, `lm-studio`, `vllm` | Local OpenAI-compatible server | `<PREFIX>_BASE_URL`, key optional | `ollama-openai-qwen2.5-3b` (`ollama-openai`), others none yet |
| `groq`, `openrouter`, `together-ai`, `nvidia-nim`, `perplexity`, `xai-grok`, `hugging-face` | Hosted OpenAI-compatible endpoints | `<PREFIX>_API_KEY` (`HF_TOKEN` for Hugging Face), `<PREFIX>_BASE_URL` | none yet |
| `custom-openai` | Any OpenAI-compatible endpoint | `LLM_BASE_URL`, `LLM_API_KEY` | none yet |

`.env.example` lists the exact variable names and default URLs.

### Model keys (`LlmModel`)

The Dev Desk forms (document and text translation, TCM book translation, text correction) and every CLI take the same keys. In the forms the `model` field is a dropdown built from `LlmModel`; the form and MCP reject any other value. `DEV_DESK_DEFAULT_MODEL` only preselects an entry when it is in the list. To offer another model, add a constant to `LlmModel`; for a new Claude model add the `CLAUDE_CHAT_*`, `CLAUDE_SKILL_*` and `CLAUDE_SESSION_*` constants together.

| Key | Where it is offered |
| --- | --- |
| `claude-chat-opus-5.5`, `claude-chat-sonnet-5.5`, `claude-chat-haiku-5.5`, `claude-chat-fable-5.2` | all forms |
| `anthropic-opus-5.5`, `anthropic-sonnet-5.5`, `anthropic-haiku-5.5`, `anthropic-fable-5.2` | all forms |
| `deepseek-v4-flash`, `gemini-3.6-flash` | all forms |
| `ollama-qwen3-4b`, `ollama-openai-qwen2.5-3b` | all forms |
| `claude-skill-<opus\|sonnet\|haiku>-5.5`, `claude-skill-fable-5.2` (`/<skill>` and `@<effort>` on the CLI and in the key) | document translation, and `translate` of the TCM translation |
| `claude-session-<opus\|sonnet\|haiku>-5.5`, `claude-session-fable-5.2` | `translate` of the TCM translation only |
| `dummy` (no LLM call) | document and text translation |

### Engine keys (custom, `claude-skill-*` and `claude-session-*`)

These two are not `java-ai` providers. They take the model and effort of the matching `claude-chat` key, but run the Claude Code CLI as a translation engine instead of a chat client, so they are only accepted for the `translate` step (and the default) of the TCM translation, plus `claude-skill-*` in the document translation plugin.

| Key | What it does | Where it works | Notes |
| --- | --- | --- | --- |
| `claude-skill-<model>[/<skill>][@effort]` | Runs the skill (`/<skill>` in the key, else `TCM_CLAUDE_SKILL*` / `DOCTRANS_CLAUDE_SKILL_*`, default `dich-giao-trinh-markdown`) once on the whole document | TCM CLI (`--llm translate=...`, `TCM_LLM_TRANSLATE`), Dev Desk TCM plugin, and the document translation plugin (`.md`, `.txt`, `.docx`) | Skips `correct-text`, `refine-translation` and `load-glossary`; needs the skill in `~/.claude/skills`; unattended run with file access, so only translate trusted documents. Skill name and limits: `TCM_CLAUDE_SKILL*` |
| `claude-session-<model>[@effort]` | Translates section by section in one Claude CLI session per document | TCM CLI and Dev Desk TCM plugin | Skips `refine-translation`; strictly sequential, no per-section cache, context limit unverified. `CLAUDE_CLI_MAX_TURNS` limits each section |

For any other step an engine key is rejected, and in `default` it applies to `translate` only: every other step gets the matching `claude-chat-<model>[@<effort>]`. Full behavior, variables and limits: [tool-doc-trans-tcm-core](modules/tool-core/tool-doc-trans-tcm-core/README.md#claude-skill-engine).

## Run

Building and running jars (`tools/run-jar.sh`, `dev.env`, Dev Desk startup, `Run tool-doc-trans-tcm-core`) and building portable apps without a JDK are described in [tools/README.md](tools/README.md).
