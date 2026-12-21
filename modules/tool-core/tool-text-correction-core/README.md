# tool-text-correction-core

LLM spelling and OCR error correction for Markdown documents. Root package: `tungnn.tutor.java.tool.textcorrection`.

| Class | Content |
| --- | --- |
| `TextCorrectionService` | Builds a corrector from an `LlmChoice`, with the answer cache |
| `MarkdownTextCorrector` | Corrects a Markdown document section by section |
| `CorrectionProfile` | Which kind of errors and which prompt to use |
| `CorrectionFix`, `CorrectionResult`, `SourceCorrection` | What was changed |
| `CorrectionReportUtils` | Report of the fixes |

Prompts are in the module resources. Used by the Dev Desk plugin [plugin-text-correction](../../tool-dev-desk/tool-dev-desk-plugins/plugin-text-correction/README.md).
