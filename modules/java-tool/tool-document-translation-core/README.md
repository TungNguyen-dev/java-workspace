# tool-document-translation-core

Translation of text and documents with an LLM. Root package: `tungnn.tutor.java.tool.doctrans`.

Design and internals (Vietnamese): [docs/subsystems/document-translation.md](../../../docs/subsystems/document-translation.md).

| Package | Content |
| --- | --- |
| `core.text` | `TextTranslator`, `LanguageCode`, requests and results |
| `core.text.impl` | `LlmTextTranslator`, `DummyTextTranslator` |
| `core.document` | `DocumentTranslator` and its request/result/error types |
| `core.document.impl` | Word, Excel, SlideShow (PowerPoint) and Markdown translators |
| `core.cache` | `TranslationCache`, `CsvFileTranslationCache` (translation memory), `NoOpTranslationCache` |
| `service` | `DocumentTranslationService`, `DefaultDocumentTranslationService` |

Prompt templates (`prompt-trans-dongy-*.md`) live in the module resources.

Used by [tool-document-translation-app](../../tool-document-translation/tool-document-translation-app/README.md), [plugin-docs-trans](../../tool-dev-desk/tool-dev-desk-plugins/plugin-docs-trans/README.md) and `tool-med-doc-trans-core` (for `LanguageCode` only).
