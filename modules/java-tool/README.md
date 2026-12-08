# java-tool

Core libraries shared by the tool applications. Several are also runnable jars (`-all` shaded jar) and are hosted as plugins by [tool-dev-desk](../tool-dev-desk/README.md).

| Module | Content | Runnable |
| --- | --- | --- |
| [`tool-ai-usage-core`](tool-ai-usage-core/README.md) | Usage, balance and cost report of AI provider accounts | `AiUsageApp` |
| [`tool-citation-check-core`](tool-citation-check-core/README.md) | Checks the citations of a document against its reference list and online sources | yes |
| [`tool-crawler-core`](tool-crawler-core/README.md) | Selenium web crawlers that write Markdown | `WebCrawlApp` |
| [`tool-document-translation-core`](tool-document-translation-core/README.md) | Text and document (Word/Excel/PowerPoint/Markdown) translation | no |
| [`tool-text-correction-core`](tool-text-correction-core/README.md) | LLM spelling and OCR correction of Markdown | no |
| [`tool-med-doc-trans-core`](tool-med-doc-trans-core/README.md) | Medical (Dong y) document translation pipeline | yes |
| [`tool-personal-finance-core`](tool-personal-finance-core/README.md) | Personal finance transactions sync | yes |
| [`tool-todo-task-core`](tool-todo-task-core/README.md) | Todo tasks in an Obsidian vault | yes |

Running jars: [tools/README.md](../../tools/README.md).
