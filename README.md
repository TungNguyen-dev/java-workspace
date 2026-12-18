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

Every place that picks an LLM (CLI `--llm`, the `model` fields of Dev Desk plugins, `TCM_LLM_*`, ...) takes one spec: `provider:model[@effort]`. The model is always required and is everything after the first `:` (`ollama:qwen3:8b` is the model `qwen3:8b`). The effort (`low`, `medium`, `high`, `xhigh`, `max`) is written after `@` and only `claude-chat` takes it, e.g. `claude-chat:opus-5.5@high`. A short Claude model such as `opus-5.5` is expanded to `claude-opus-5-5`; aliases (`opus`, `sonnet`) and full ids are kept. Details: [docs/subsystems/java-ai.md](docs/subsystems/java-ai.md).

### Providers (`java-ai`)

| Spec | Backend | Credentials in `dev.env` | Example |
| --- | --- | --- | --- |
| `claude-chat` | `claude -p` command line, uses the Claude Code login, no API key | `CLAUDE_CLI_PATH`, `CLAUDE_CLI_EFFORT` (fallback effort), `CLAUDE_CLI_TIMEOUT_SECONDS`, `CLAUDE_CLI_MAX_TURNS` | `claude-chat:sonnet@medium` |
| `anthropic` | Anthropic API | `ANTHROPIC_API_KEY`, `ANTHROPIC_BASE_URL` | `anthropic:claude-sonnet-5-5` |
| `openai` | OpenAI API | `OPENAI_API_KEY`, `OPENAI_BASE_URL` | `openai:<model>` |
| `google-genai` (`gemini`, `google`) | Gemini API, or Vertex AI when only `GOOGLE_CLOUD_PROJECT` is set | `GEMINI_API_KEY`, `GEMINI_BASE_URL` | `gemini:gemini-3.8-flash` |
| `deepseek` | DeepSeek API | `DEEPSEEK_API_KEY`, `DEEPSEEK_BASE_URL` | `deepseek:deepseek-flash` |
| `mistral-ai` (`mistral`) | Mistral API | `MISTRAL_AI_API_KEY`, `MISTRAL_AI_BASE_URL` | `mistral:<model>` |
| `bedrock-converse` (`bedrock`) | AWS Bedrock Converse | AWS credentials, `AWS_REGION` | `bedrock:<model id>` |
| `ollama` | Ollama native API | `OLLAMA_NATIVE_BASE_URL` (default `http://localhost:11434`) | `ollama:qwen3:8b` |
| `ollama-openai`, `lm-studio`, `vllm` | Local OpenAI-compatible server | `<PREFIX>_BASE_URL`, key optional | `lm-studio:<model>` |
| `groq`, `openrouter`, `together-ai`, `nvidia-nim`, `perplexity`, `xai-grok`, `hugging-face` | Hosted OpenAI-compatible endpoints | `<PREFIX>_API_KEY` (`HF_TOKEN` for Hugging Face), `<PREFIX>_BASE_URL` | `openrouter:<model>` |
| `custom-openai` | Any OpenAI-compatible endpoint | `LLM_BASE_URL`, `LLM_API_KEY` | `custom-openai:<model>` |

`.env.example` lists the exact variable names and default URLs.

### Dev Desk model list

The Dev Desk forms (document and text translation, TCM book translation, text correction) do not take a typed spec: the `model` field is a dropdown built from the enum `LlmModel` (`modules/java-infra/java-ai`). The form and MCP reject any other value. `claude-chat` always runs with effort `medium`. `DEV_DESK_DEFAULT_MODEL` only preselects an entry when it is in the list. To offer another model, add a constant to `LlmModel`. The CLI (`--llm`, `TCM_LLM_*`) still takes any spec.

| Spec | Where it is offered |
| --- | --- |
| `claude-chat:opus-5.5@medium`, `claude-chat:sonnet-5.5@medium`, `claude-chat:haiku-5.5@medium`, `claude-chat:fable-5.2@medium` | all forms |
| `anthropic:claude-opus-5-5`, `anthropic:claude-sonnet-5-5`, `anthropic:claude-haiku-5-5`, `anthropic:claude-fable-5-2` | all forms |
| `deepseek:deepseek-flash`, `google-genai:gemini-3.8-flash` | all forms |
| `ollama:qwen3:8b`, `ollama-openai:qwen2.5:3b` | all forms |
| `claude-skill:<claude model>@medium` (or `claude-skill/<skill>:...` on the CLI) | document translation, and `translate` of the TCM translation |
| `claude-session:<claude model>@medium` | `translate` of the TCM translation only |
| `dummy` (no LLM call) | document and text translation |

### Engine specs (custom, `claude-skill` and `claude-session`)

These two are not `java-ai` providers. They take the model and effort of a plain `claude-chat` spec, but run the Claude Code CLI as a translation engine instead of a chat client, so they are only accepted for the `translate` step (and the default) of the TCM translation, plus `claude-skill` in the document translation plugin.

| Spec | What it does | Where it works | Notes |
| --- | --- | --- | --- |
| `claude-skill[/<skill>]:<model>[@effort]` | Runs the skill (`/<skill>` in the spec, else `TCM_CLAUDE_SKILL*` / `DOCTRANS_CLAUDE_SKILL_*`, default `dich-giao-trinh-markdown`) once on the whole document | TCM CLI (`--llm translate=...`, `TCM_LLM_TRANSLATE`), Dev Desk TCM plugin, and the document translation plugin (`.md`, `.txt`, `.docx`) | Skips `correct-text`, `refine-translation` and `load-glossary`; needs the skill in `~/.claude/skills`; unattended run with file access, so only translate trusted documents. Skill name and limits: `TCM_CLAUDE_SKILL*` |
| `claude-session:<model>[@effort]` | Translates section by section in one Claude CLI session per document | TCM CLI and Dev Desk TCM plugin | Skips `refine-translation`; strictly sequential, no per-section cache, context limit unverified. `CLAUDE_CLI_MAX_TURNS` limits each section |

For any other step an engine spec is rejected, and in `default` it applies to `translate` only: every other step gets the plain `claude-chat:<model>@<effort>`. Full behavior, variables and limits: [tool-doc-trans-tcm-core](modules/tool-core/tool-doc-trans-tcm-core/README.md#claude-skill-engine).

## Run

Building and running jars (`tools/run-jar.sh`, `dev.env`, Dev Desk startup, `Run tool-doc-trans-tcm-core`) and building portable apps without a JDK are described in [tools/README.md](tools/README.md).
