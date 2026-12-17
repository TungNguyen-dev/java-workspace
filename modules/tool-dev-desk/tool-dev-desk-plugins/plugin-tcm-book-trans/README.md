# plugin-tcm-book-trans

Dev Desk plugin `tcm-book-trans`, using [tool-doc-trans-tcm-core](../../../tool-core/tool-doc-trans-tcm-core/README.md): converts, OCR-cleans, translates and refines medical (Dong y) documents with an LLM (`TcmBookTranslateTool`). Each run is archived (`RunArchiveUtils`).

Needs the LLM variables of the chosen provider (`DEV_DESK_DEFAULT_MODEL`, `*_API_KEY`) and the `TCM_CLAUDE_SKILL*` variables for the translate engine (see `dev.env`). It is the second step of the sample pipeline `tcm-book-zh-vi` (see [pipelines](../../README.md#tool-pipelines)).

## Steps in the form

The group **Steps** lists every step of the workflow as a checkbox, numbered like the files of the run folder: `00 ingest-document`, `01 correct-text`, `02 flag-source-issues`, `03 rebuild-structure`, `04 load-glossary`, `05 translate-segments`, `06 refine-translation`, `07 format-translation`, `08 run-auto-qa` and `09 export-docx`. The four steps that always run (`ingest-document`, `flag-source-issues`, `load-glossary`, `run-auto-qa`) are ticked and locked (the server always reads them as `true`); the field names are `step-<name>`. Unticking `correct-text` does not skip reading the source: it only turns the OCR cleanup off. Each LLM step also has an **LLM: `<name>`** field under Advanced (`llm-<name>`).
