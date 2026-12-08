# plugin-docs-trans

Dev Desk plugin `docs-trans`, using [tool-document-translation-core](../../../java-tool/tool-document-translation-core/README.md). Tools: `DocumentTranslateTool` (Word, Excel, PowerPoint, Markdown) and `TextTranslateTool` (plain text), both with an LLM translator chosen through `DOCTRANS_TRANSLATOR_PROVIDER` and the provider's `*_API_KEY` / `*_MODEL` variables.

`DOCTRANS_PROMPT_DIR` (directory whose `.md`/`.txt` files are added to the system prompt in file name order) and `DOCTRANS_PROMPT` (inline text) add translation instructions, for example [docs/prompts/doctrans-dongy](../../../../docs/prompts/doctrans-dongy/dongy.md). Both can also be set in `llm.properties`; a relative directory is resolved against the plugin data directory. The translation memory is keyed by target language and source text only, so changing the instructions does not retranslate cached segments.
