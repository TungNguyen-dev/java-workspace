# java-document

Document reading, writing and conversion. Root package: `tungnn.tutor.java.infra.document`.

| Package | Content |
| --- | --- |
| `adapter.office` | Word (`WordUtils`), Excel (`ExcelDocumentUtils`, `ExcelEditorUtils`), PowerPoint (`PowerPointUtils`), text extraction |
| `adapter.pdf` | `PdfDocumentUtils` and position-aware text strippers |
| `adapter.markdown` | Markdown model (sections, blocks, outline), `MarkdownPipeline`, `MarkdownRefiner` |
| `converter` | `DocxMarkdownConverterUtils`, `MarkdownDocxConverterUtils`, `SourceMarkdownUtils` |
| `ingestion` | `TikaUtils` |
| `sample` | Runnable Excel examples |

Used by the translation, citation check and text correction tools.
