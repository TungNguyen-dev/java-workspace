# tool-core

Libraries shared by the tool applications. A `-core` module does one reusable job; a `-workflow` module chains several cores into a multi-step process with domain knowledge. Several are also runnable jars (`-all` shaded jar) and are hosted as plugins by [tool-dev-desk](../tool-dev-desk/README.md).

Rule: a module here depends only on `java-infra`, `java-foundation` and lower layers of `tool-core`, never on `tool-dev-desk` or any application (see [layers](../../../docs/architecture/overview.md)). Applications (Dev Desk plugins, CLI jars) depend on the cores, not the other way round.

| Module | Content | Runnable |
| --- | --- | --- |
| [`tool-llm-core`](tool-llm-core/README.md) | LLM choice, configuration and chat without depending on `java-ai` directly | no |
| [`tool-document-converter-core`](tool-document-converter-core/README.md) | DOCX ↔ Markdown and text extraction | no |
| [`tool-ai-usage-core`](tool-ai-usage-core/README.md) | Usage, balance and cost report of AI provider accounts | `AiUsageApp` |
| [`tool-ai-history-core`](tool-ai-history-core/README.md) | Work blocks from the local history of AI coding tools | `AiHistoryApp` |
| [`tool-citation-check-core`](tool-citation-check-core/README.md) | Checks the citations of a document against its reference list and online sources | yes |
| [`tool-crawler-core`](tool-crawler-core/README.md) | Selenium web crawlers that write Markdown | `CrawlerApp` |
| [`tool-doc-trans-core`](tool-doc-trans-core/README.md) | Text and document (Word/Excel/PowerPoint/Markdown) translation | no |
| [`tool-text-correction-core`](tool-text-correction-core/README.md) | LLM spelling and OCR correction of Markdown | no |
| [`tool-doc-trans-tcm-core`](tool-doc-trans-tcm-core/README.md) | Traditional Chinese Medicine textbook translation workflow | yes |
| [`tool-finance-sync-core`](tool-finance-sync-core/README.md) | Personal finance transactions sync | yes |
| [`tool-todo-core`](tool-todo-core/README.md) | Todo tasks in an Obsidian vault | yes |
| [`tool-price-compare-core`](tool-price-compare-core/README.md) | Finds a product by name on several shops, crawls prices and computes the final price | `PriceCompareApp` |
| [`tool-db-schema-core`](tool-db-schema-core/README.md) | Metadata of a PostgreSQL or Oracle schema over JDBC | `DbSchemaApp` |
| [`tool-subtitle-core`](tool-subtitle-core/README.md) | Subtitles of a video with whisper.cpp, optionally translated by an LLM, added as soft tracks with ffmpeg | `SubtitleApp` |

Running jars: [tools/README.md](../../../tools/README.md).
