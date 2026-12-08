# tool-document-translation-core

Translation of text and documents with an LLM. Root package: `tungnn.tutor.java.tool.doctrans`.

Design and internals (Vietnamese): [docs/subsystems/document-translation.md](../../../docs/subsystems/document-translation.md).

| Package | Content |
| --- | --- |
| `service` | `TranslationService`, the single entry point for text, document and Markdown translation |
| `core` | `LanguageCode`, `TranslationContext`, `TranslationError`, `TranslationErrorCode`, `TranslationStats`, `TranslationOutputNameUtils` |
| `core.text` | `TextTranslator`, requests, results, `BatchPolicy`, `BatchOverride` |
| `core.text.impl` | `LlmTextTranslator`, `DummyTextTranslator` |
| `core.document` | `DocumentFormat`, `DocumentTranslator` and its request/result types |
| `core.document.impl` | Word, Excel, SlideShow (PowerPoint) and Markdown translators |
| `core.markdown` | `MarkdownTranslationEngine`, the SPI for whole-document Markdown engines |
| `core.glossary` | `Glossary`, `GlossaryEntry` |
| `core.cache` | `TranslationCache`, `CsvFileTranslationCache` (translation memory), `NoOpTranslationCache` |

Prompt templates (`prompt-trans-dongy-*.md`) live in the module resources.

Used by [tool-document-translation-app](../../tool-document-translation/tool-document-translation-app/README.md), [plugin-docs-trans](../../tool-dev-desk/tool-dev-desk-plugins/plugin-docs-trans/README.md) and `tool-med-doc-trans-core` (its engines implement `MarkdownTranslationEngine`).
