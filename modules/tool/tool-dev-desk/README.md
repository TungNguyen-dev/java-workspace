# tool-dev-desk

Dev Desk: a web UI (Spring MVC + Thymeleaf) that builds the interface of each tool automatically from its parameter specs. Tools are delivered as plugins (zip files) loaded at runtime, optionally hot-reloaded.

Design and internals (Vietnamese): [docs/subsystems/dev-desk.md](../../../docs/subsystems/dev-desk.md). Adding a plugin: [docs/guides/add-dev-desk-plugin.md](../../../docs/guides/add-dev-desk-plugin.md).

| Module | Content |
| --- | --- |
| [`tool-dev-desk-api`](tool-dev-desk-api/README.md) | Plugin contract: `ToolResult`, `ToolContext`, `ParamSpec`, `ToolLayout`, `ToolFile`, `Experimental` |
| [`tool-dev-desk-core`](tool-dev-desk-core/README.md) | Plugin loading (`PluginService`, `IsolatedPluginClassLoader`, `PluginWatcher`), `ToolRegistry`, pipelines |
| [`tool-dev-desk-mcp`](tool-dev-desk-mcp/README.md) | MCP server bridge that publishes the registered tools |
| [`tool-dev-desk-app`](tool-dev-desk-app/README.md) | The Spring Boot web application |
| `tool-dev-desk-plugins/*` | Plugins, see below |

## Plugins

Each plugin builds a zip into `dist/plugins/` and declares itself in `src/main/resources/plugin.properties` (`plugin.id`, `plugin.class`, `plugin.version`, `plugin.provider`, `plugin.description`).

| Plugin id | Module | Content |
| --- | --- | --- |
| `ai-usage` | [plugin-ai-usage](tool-dev-desk-plugins/plugin-ai-usage/README.md) | AI provider usage, balance and cost |
| `base64` | [plugin-base64](tool-dev-desk-plugins/plugin-base64/README.md) | Base64 encode/decode |
| `citation-check` | [plugin-citation-check](tool-dev-desk-plugins/plugin-citation-check/README.md) | Citation checker |
| `crawler` | [plugin-crawler](tool-dev-desk-plugins/plugin-crawler/README.md) | Web crawler to Markdown |
| `document-converter` | [plugin-document-converter](tool-dev-desk-plugins/plugin-document-converter/README.md) | DOCX ↔ Markdown, text extraction |
| `doc-trans` | [plugin-doc-trans](tool-dev-desk-plugins/plugin-doc-trans/README.md) | Document and text translation |
| `llm-chat` | [plugin-llm-chat](tool-dev-desk-plugins/plugin-llm-chat/README.md) | Chat with an LLM chosen by provider, model and effort |
| `price-compare` | [plugin-price-compare](tool-dev-desk-plugins/plugin-price-compare/README.md) | Product price comparison (experimental) |
| `subtitle` | [plugin-subtitle](tool-dev-desk-plugins/plugin-subtitle/README.md) | Video subtitles with whisper.cpp and ffmpeg, optionally translated by an LLM |
| `tcm-book-trans` | [plugin-tcm-book-trans](tool-dev-desk-plugins/plugin-tcm-book-trans/README.md) | TCM textbook translation |
| `text-correction` | [plugin-text-correction](tool-dev-desk-plugins/plugin-text-correction/README.md) | Spelling and OCR correction |

Build all plugins with `mvn -f modules/tool/tool-dev-desk/pom.xml clean package -DskipTests`. To run the app with the plugins, see [tools/README.md](../../../tools/README.md).

## Tool pipelines

A pipeline chains tools: the file returned by a step becomes the input file of the next one. Each `*.json` file in `<DEV_DESK_DATA_DIR>/pipelines/` shows up as the tool `pipeline-<id>`, with the parameters of every step on one form. With `DEV_DESK_WATCH=true` changed files are reloaded.

```bash
mkdir -p modules/tool/tool-dev-desk/dist/data/pipelines
cp modules/tool/tool-dev-desk/pipelines/*.json modules/tool/tool-dev-desk/dist/data/pipelines/
```

| Field | Meaning |
| --- | --- |
| `id`, `name`, `description`, `category` | How the pipeline is listed; only `id` is required |
| `steps[].toolId` | Tool to run; its plugin must be loaded |
| `steps[].label` | Name shown on the form and in the result |
| `steps[].params` | Default parameter values, as strings. An option must match exactly, a boolean is `true` or `false` |
| `steps[].inputParam` | Parameter that receives the previous file, default `file` |

The sample `tcm-book-zh-vi` needs the `document-converter` and `tcm-book-trans` plugins. The translator corrects OCR errors in its own `text-correct` step and reads `.docx` itself, so the first step is only there to show how steps are chained. A copy of the earlier sample in the data directory still sets `step-fix-ocr` and is rejected: copy the file again.
