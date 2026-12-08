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
| `modules/java-tool` | Core libraries of the tools: citation check, crawler, translation, medical document translation, finance, todo, AI usage | [README](modules/java-tool/README.md) |
| `modules/spring-core` | Spring Boot samples | [README](modules/spring-core/README.md) |
| `modules/tool-crawler` | Spring Boot application that crawls courses and documentation | [README](modules/tool-crawler/README.md) |
| `modules/tool-document-translation` | Spring Boot REST application that translates documents | [README](modules/tool-document-translation/README.md) |
| `modules/tool-dev-desk` | Web UI that generates forms for tool plugins, plus plugins and pipelines | [README](modules/tool-dev-desk/README.md) |

Other folders: `tools/` holds the run and packaging scripts, `storage/` the local input and output of the tools, `docs/` the technical docs (Vietnamese): architecture, guides, subsystems and design decisions, see [docs/README.md](docs/README.md).

## Applications

| Application | What it does | Details |
| --- | --- | --- |
| Dev Desk (`tool-dev-desk-app`) | Web UI at http://127.0.0.1:8080 hosting the plugins: Base64, Citation Checker, Web Crawler, Browser Setup, document converter, document translation, medical document translation, text correction | [tool-dev-desk](modules/tool-dev-desk/README.md) |
| `tool-med-doc-trans-core` | CLI that corrects, translates and refines Traditional Chinese Medicine documents | [README](modules/java-tool/tool-med-doc-trans-core/README.md) |
| `tool-citation-check-core` | CLI that checks citations against the reference list and online sources | [README](modules/java-tool/tool-citation-check-core/README.md) |
| `tool-ai-usage-core` | CLI that reports usage, balance and cost of AI provider accounts | [README](modules/java-tool/tool-ai-usage-core/README.md) |
| `tool-todo-task-core` | CLI for Obsidian Tasks style todos | [README](modules/java-tool/tool-todo-task-core/README.md) |
| `tool-personal-finance-core` | CLI that syncs personal finance transactions | [README](modules/java-tool/tool-personal-finance-core/README.md) |
| `tool-crawler-app` | Spring Boot crawler runner | [README](modules/tool-crawler/tool-crawler-app/README.md) |
| `tool-document-translation-app` | REST API for document translation jobs | [README](modules/tool-document-translation/tool-document-translation-app/README.md) |

## Run

Building and running jars (`tools/run-jar.sh`, `dev.env`, Dev Desk startup, `Run tool-med-doc-trans-core`) and building portable apps without a JDK are described in [tools/README.md](tools/README.md).
