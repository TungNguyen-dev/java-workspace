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
| `modules/java/java-core` | Plain Java demos and samples: JLS, design patterns, algorithms, architecture | [README](modules/java/java-core/README.md) |
| `modules/java/java-sample` | Runnable samples, one module per library: language and JDK basics, the Claude API | [README](modules/java/java-sample/README.md) |
| `modules/java/java-base` | Foundation: `java-base-starter`, `java-logging`, `java-testing`, `java-foundation` (utilities) | [README](modules/java/java-base/README.md) |
| `modules/java/java-infra` | Wrappers over third-party libraries and services: `java-component` (one library each) and `java-composite` (combinations, e.g. AI, AWS, embedding) | [README](modules/java/java-infra/README.md) |
| `modules/tool/tool-core` | Core libraries and workflows of the tools: citation check, crawler, translation, TCM textbook translation, finance, todo, AI usage, LLM and document conversion facades, database schema metadata, video subtitles | [README](modules/tool/tool-core/README.md) |
| `modules/spring/spring-core` | Shared Spring Boot parent pom and Spring Framework demos (web, webflux, websocket, aop, validation, scheduling, cache, http client) | [README](modules/spring/spring-core/README.md) |
| `modules/spring/spring-boot` | Spring Boot demos (minimal app, actuator) | [README](modules/spring/spring-boot/README.md) |
| `modules/spring/spring-projects` | Demos of Spring projects (data, security, batch, integration, Kafka, AMQP, Vault, file import) | [README](modules/spring/spring-projects/README.md) |
| `modules/spring/spring-ai-agent` | Experimental demo of Spring AI Agent: a dog adoption graph with tools, a guardrail, a human review and checkpoints, on a local Ollama model (Spring Boot 4.2) | [README](modules/spring/spring-ai-agent/README.md) |
| `modules/tool/tool-dev-desk` | Web UI that generates forms for tool plugins, plus plugins and pipelines | [README](modules/tool/tool-dev-desk/README.md) |
| `modules/benchmark/java-benchmark` | JMH benchmarks of workspace code | [README](modules/benchmark/java-benchmark/README.md) |
| `modules/workspace-rules` | Tests that enforce the module layering rules | [README](modules/workspace-rules/README.md) |

Other folders: `tools/` holds the run and packaging scripts, `storage/` the local input and output of the tools, `docs/` the technical docs (Vietnamese): architecture, guides, subsystems and design decisions, see [docs/README.md](docs/README.md).

## Applications

| Application | What it does | Details |
| --- | --- | --- |
| Dev Desk (`tool-dev-desk-app`) | Web UI at http://127.0.0.1:8080 hosting the plugins: Base64, Citation Checker, Web Crawler, document converter, document translation, TCM textbook translation, text correction, price comparison, LLM chat | [tool-dev-desk](modules/tool/tool-dev-desk/README.md) |
| `tool-doc-trans-tcm-core` | CLI that corrects, translates and refines Traditional Chinese Medicine documents | [README](modules/tool/tool-core/tool-doc-trans-tcm-core/README.md) |
| `tool-citation-check-core` | CLI that checks citations against the reference list and online sources | [README](modules/tool/tool-core/tool-citation-check-core/README.md) |
| `tool-ai-usage-core` | CLI that reports usage, balance and cost of AI provider accounts | [README](modules/tool/tool-core/tool-ai-usage-core/README.md) |
| `tool-ai-history-core` | CLI that turns the local history of AI coding tools into work blocks | [README](modules/tool/tool-core/tool-ai-history-core/README.md) |
| `tool-db-schema-core` | CLI that prints the metadata of a PostgreSQL or Oracle schema | [README](modules/tool/tool-core/tool-db-schema-core/README.md) |
| `tool-subtitle-core` | CLI that generates subtitles for a video, optionally translates them and adds them as soft tracks | [README](modules/tool/tool-core/tool-subtitle-core/README.md) |
| `tool-todo-core` | CLI for Obsidian Tasks style todos | [README](modules/tool/tool-core/tool-todo-core/README.md) |
| `tool-finance-sync-core` | CLI that syncs personal finance transactions | [README](modules/tool/tool-core/tool-finance-sync-core/README.md) |
| `tool-price-compare-core` | CLI that finds a product by name on several shops and compares the final price | [README](modules/tool/tool-core/tool-price-compare-core/README.md) |

## LLM models

Every place that picks an LLM (CLI flags, the `provider`/`model`/`effort`/`temperature` fields of Dev Desk plugins, `TCM_LLM_*`, `FINANCE_LLM_*`, ...) sets four separate values: the **provider**, the **model** (a key of the enum `LlmModel` in `modules/java/java-infra/java-composite/java-ai`), an optional **effort** (`low`, `medium`, `high`, `xhigh`, `max`) and an optional **temperature**. A provider only accepts the models it runs, the effort only the models that support one, and the temperature only inside the range of the provider; a wrong combination fails with the valid values. On the CLI the flags are `--provider`, `--model`, `--effort`, `--temperature`; in `dev.env` the variables end in `_PROVIDER`, `_MODEL`, `_EFFORT`, `_TEMPERATURE` (for example `DEV_DESK_DEFAULT_PROVIDER`). The old `<model-key>[/<skill>][@<effort>]` keys, `--llm` and `CLAUDE_CLI_EFFORT` are gone. Details: [docs/subsystems/java-ai.md](docs/subsystems/java-ai.md).

### Providers (`java-ai`)

| Provider | Backend | Credentials in `dev.env` | Models |
| --- | --- | --- | --- |
| `claude-cli` | `claude -p` command line, one independent command per request (no shared session), uses the Claude Code login | `CLAUDE_CLI_PATH`, `CLAUDE_CLI_TIMEOUT_SECONDS`, `CLAUDE_CLI_MAX_TURNS` | `claude-opus-5.6`, `claude-sonnet-5.6`, `claude-haiku-5.5`, `claude-fable-5.2` |
| `anthropic` | Anthropic API | `ANTHROPIC_API_KEY`, `ANTHROPIC_BASE_URL` | the four Claude models |
| `openai` | OpenAI API | `OPENAI_API_KEY`, `OPENAI_BASE_URL` | none yet |
| `google-genai` (`gemini`, `google`) | Gemini API, or Vertex AI when only `GOOGLE_CLOUD_PROJECT` is set | `GEMINI_API_KEY`, `GEMINI_BASE_URL` | `gemini-3.6-flash` |
| `deepseek` | DeepSeek API | `DEEPSEEK_API_KEY`, `DEEPSEEK_BASE_URL` | `deepseek-v4-flash` |
| `mistral-ai` (`mistral`) | Mistral API | `MISTRAL_AI_API_KEY`, `MISTRAL_AI_BASE_URL` | none yet |
| `bedrock-converse` (`bedrock`) | AWS Bedrock Converse | AWS credentials, `AWS_REGION` | none yet |
| `ollama` | Ollama native API | `OLLAMA_NATIVE_BASE_URL` (default `http://localhost:11434`) | `qwen3-4b` |
| `ollama-openai`, `lm-studio`, `vllm` | Local OpenAI-compatible server | `<PREFIX>_BASE_URL`, key optional | `qwen2.5-3b` (`ollama-openai`), others none yet |
| `groq`, `openrouter`, `together-ai`, `nvidia-nim`, `perplexity`, `xai-grok`, `hugging-face` | Hosted OpenAI-compatible endpoints | `<PREFIX>_API_KEY` (`HF_TOKEN` for Hugging Face), `<PREFIX>_BASE_URL` | none yet |
| `custom-openai` | Any OpenAI-compatible endpoint | `LLM_BASE_URL`, `LLM_API_KEY` | none yet |

`.env.example` lists the variables to fill in and, as comments, the optional variables this project names; vendor base URLs and their defaults are in the [java-ai README](modules/java/java-infra/java-composite/java-ai/README.md#configuration).

### Models, effort and temperature

The Dev Desk forms (document and text translation, TCM book translation, text correction) and every CLI take the same values. In the forms `provider` and `model` are dropdowns built from `LlmProvider` and `LlmModel`; the form and MCP reject any other value. To offer another model, add a constant to `LlmModel` and list it in the `models` of the providers that run it.

| Model | Effort | Providers |
| --- | --- | --- |
| `claude-opus-5.6`, `claude-sonnet-5.6`, `claude-haiku-5.5`, `claude-fable-5.2` | `low` to `max` | `claude-cli`, `anthropic` |
| `gemini-3.6-flash` | `low`, `medium`, `high` | `google-genai` |
| `deepseek-v4-flash` | `high`, `max` | `deepseek` |
| `qwen3-4b`, `qwen2.5-3b` | none | `ollama`, `ollama-openai` |

Without an effort the Claude CLI providers use `medium`; the other providers use their own default. The Claude CLI providers take no temperature; `anthropic` takes 0 to 1, the others 0 to 2. Document and text translation also offer `dummy` as a provider (no LLM call).

### Claude skill and session

With the `claude-cli` provider a translation can also use the CLI in two other ways. These are choices of the tool, not providers. The old names `claude-chat`, `claude-session` and `claude-skill` are rejected.

| Choice | What it does | Where it works | Notes |
| --- | --- | --- | --- |
| Skill (`--skill`, the **Skill name** field, or `TCM_CLAUDE_SKILL` for TCM) | Runs the skill once on the whole document | TCM CLI, Dev Desk TCM plugin, and the document translation plugin (`.md`, `.txt`, `.docx`) | Skips `refine-translation`; the glossary is passed for Markdown and text; needs the skill in `~/.claude/skills`; unattended run with file access, so only translate trusted documents |
| Session (`--claude-session`, the **Claude session** field) | Translates section by section in one Claude CLI session per document | TCM CLI and Dev Desk TCM plugin | Skips `refine-translation`; strictly sequential, no per-section cache, context limit unverified. `CLAUDE_CLI_MAX_TURNS` limits each section |

Both need `claude-cli` for the `translate` step and cannot be used together. Full behavior, variables and limits: [tool-doc-trans-tcm-core](modules/tool/tool-core/tool-doc-trans-tcm-core/README.md#claude-skill-engine).

## Run

Building and running jars (`tools/run-jar.sh`, `dev.env`, Dev Desk startup, `Run tool-doc-trans-tcm-core`) and building portable apps without a JDK are described in [tools/README.md](tools/README.md).
