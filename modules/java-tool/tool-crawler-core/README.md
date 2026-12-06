# tool-crawler-core

Selenium based web crawlers that turn pages into Markdown. Root package: `tungnn.tutor.java.tool.crawler`; command line entry `WebCrawlApp`.

| Package | Content |
| --- | --- |
| `core` | `WebCrawler`, `AbstractWebCrawler`, `WebCrawlerRegistry` |
| `core.impl` | `GenericWebCrawler`, `SpringDocWebCrawler`, `AwsDocSdkWebCrawler`, `JavaJlsWebCrawler`, `CourseraWebCrawler`, `YoutubeWebCrawler` |
| `service` | `WebCrawlService`, `DefaultWebCrawlService` |
| `output` | `FileCrawlResultWriter`, `ObsidianCrawlResultWriter`, `WebClipUtils` |
| `refine` | `LlmTranscriptRefiner`: LLM clean-up of transcripts |
| `course` | `Course`, `CourseFileUtils` |

## Configuration

Chrome comes from `java-selenium`: `WEBDRIVER_*` variables (see `dev.env`). LLM refinement uses `java-ai`; notes can be written to an Obsidian vault through `java-obsidian`.

Used by [tool-crawler-app](../../tool-crawler/tool-crawler-app/README.md) and the Dev Desk plugin [plugin-crawler](../../tool-dev-desk/tool-dev-desk-plugins/plugin-crawler/README.md).
