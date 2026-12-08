# tool-document-translation-core

Translation of text and documents with an LLM. Root package: `tungnn.tutor.java.tool.doctrans`.

Design and internals (Vietnamese): [docs/subsystems/document-translation.md](../../../docs/subsystems/document-translation.md).

| Package | Content |
| --- | --- |
| `service` | `TranslationService`, the single entry point for text, document and Markdown translation |
| `core` | `LanguageCode`, `TranslationOptions`, `TranslationError`, `TranslationErrorCode`, `TranslationStats`, `TranslationOutputNameUtils` |
| `core.translator.text` | `TextTranslator`, requests, results, `BatchPolicy`, `BatchOverride` |
| `core.translator.text.impl` | `LlmTextTranslator`, `DummyTextTranslator` |
| `core.translator.document` | `DocumentFormat`, `DocumentTranslator` and its request/result types |
| `core.translator.document.impl` | Word, Excel, SlideShow (PowerPoint) and Markdown translators |
| `core.glossary` | `Glossary`, `GlossaryEntry` |
| `core.cache` | `TranslationCache`, `CsvFileTranslationCache` (translation memory), `NoOpTranslationCache` |

The domain-neutral system prompts (`prompts/translate-text.md`, `prompts/translate-text-batch.md`) live in the module resources; `LlmTextTranslator.Prompts.load(dir, text)` appends instructions shared by every request, and `TranslationOptions` adds instructions to a single request. The translation memory is keyed by target language and source text, with one file per `TranslationOptions.profile`, so changing the instructions does not retranslate cached segments. Instructions without a profile skip the memory.

Used by [tool-document-translation-app](../../tool-document-translation/tool-document-translation-app/README.md), [plugin-docs-trans](../../tool-dev-desk/tool-dev-desk-plugins/plugin-docs-trans/README.md) and `tool-med-doc-trans-core` (its engines implement `DocumentTranslator` and run through `translateDocument(translator, request)`).
