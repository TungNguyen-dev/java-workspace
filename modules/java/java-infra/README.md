# java-infra

Wrappers over third-party libraries and services. Every module uses `java-base` and nothing from `tool-core` or `spring`.

## java-component

One module wraps one library or service. A component depends on `java-base` only, never on another module of `java-infra`.

| Module | Content |
| --- | --- |
| [`java-ast`](java-component/java-ast/README.md) | Java and Dockerfile parsing |
| [`java-claude-code`](java-component/java-claude-code/README.md) | Claude through the Anthropic Java SDK |
| [`java-cron-expression`](java-component/java-cron-expression/README.md) | Cron expression helpers |
| [`java-csv`](java-component/java-csv/README.md) | CSV reading and writing |
| [`java-docker`](java-component/java-docker/README.md) | docker-java wrappers |
| [`java-document`](java-component/java-document/README.md) | Word, Excel, PowerPoint, PDF, Markdown and Tika |
| [`java-ini`](java-component/java-ini/README.md) | INI files |
| [`java-jackson`](java-component/java-jackson/README.md) | JSON helpers |
| [`java-jasper`](java-component/java-jasper/README.md) | JasperReports sample |
| [`java-jol`](java-component/java-jol/README.md) | Object layout with JOL |
| [`java-kafka`](java-component/java-kafka/README.md) | Kafka producer and consumer |
| [`java-liquibase`](java-component/java-liquibase/README.md) | Liquibase sample |
| [`java-mail`](java-component/java-mail/README.md) | IMAP and Apple Mail reading |
| [`java-ocr`](java-component/java-ocr/README.md) | Tesseract OCR |
| [`java-pipeline`](java-component/java-pipeline/README.md) | Step pipeline with an interceptor chain (metrics, retry) |
| [`java-selenium`](java-component/java-selenium/README.md) | Selenium and ChromeDriver pool |
| [`java-zip`](java-component/java-zip/README.md) | Zip helpers |

## java-composite

A composite combines components (and other composites) into a larger capability.

| Module | Content |
| --- | --- |
| [`java-ai`](java-composite/java-ai/README.md) | LLM chat clients on Spring AI with caching and metering |
| [`java-aws`](java-composite/java-aws/README.md) | AWS SDK v2 service wrappers |
| [`java-embedding`](java-composite/java-embedding/README.md) | Embeddings, vector search and RAG |
| [`java-obsidian`](java-composite/java-obsidian/README.md) | Obsidian CLI and vault services |

Rule: a composite may use components and composites of a lower tier, never the other way around. Tiers are in `modules/workspace-rules/src/test/resources/layers.properties`.
