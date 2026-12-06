# tool-crawler-app

Spring Boot application that crawls courses and documentation and writes the results as Markdown notes. Root package: `tungnn.tutor.java.tool.crawler.app`; entry point `CrawlerToolAppApplication`, with `CrawlerRunner` as the command line runner.

| Package | Content |
| --- | --- |
| `command` | Runnable entry points: `CrawlApplication`, `CrawlSpringDocApp`, `CrawlAwsDocSdkApp`, `CrawlJavaJlsApp`, `ReindexNotesApp` |
| `service` | `CrawlerService`, `ObsidianService` |
| `config`, `model` | Spring configuration, course request and result models |

## Configuration

`application.yaml` keeps files under `storage/app/crawler` with the folders `01-todo` (input), `02-result` (output) and `03-done`. Chrome and Obsidian settings come from `WEBDRIVER_*` and `OBSIDIAN_*` (see `dev.env`).

## Run

Build and run: [tools/README.md](../../../tools/README.md).
