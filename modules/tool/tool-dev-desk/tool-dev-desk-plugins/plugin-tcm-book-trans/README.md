# plugin-tcm-book-trans

Dev Desk plugin `tcm-book-trans`, using [tool-doc-trans-tcm-core](../../../tool-core/tool-doc-trans-tcm-core/README.md): converts, OCR-cleans, translates and refines medical (Dong y) documents with an LLM (`TcmDocTransTool`). Each run is archived (`RunArchiveUtils`).

Needs the LLM variables of the chosen provider (`DEV_DESK_DEFAULT_MODEL`, `*_API_KEY`) and the `TCM_CLAUDE_SKILL*` variables for the translate engine (see `dev.env`). It is the second step of the sample pipeline `tcm-book-zh-vi` (see [pipelines](../../README.md#tool-pipelines)).

Extra glossary files: set `TCM_GLOSSARY_DIR` to an absolute directory path, as an environment variable or in `llm.properties` at the hub data root (see [load-glossary](../../../tool-core/tool-doc-trans-tcm-core/README.md#load-glossary)).

## Steps in the form

The group **LLM** holds the default LLM of the steps: Provider, Model, Effort, Temperature, Skill and Claude session (`provider`, `model`, `effort`, `temperature`, `skill`, `claude-session`; the last two show only for the `claude-cli` provider and cannot be used together). The translate step has the same two fields in its own box (`llm-translate-skill`, `llm-translate-claude-session`).

The group **Steps** lists every step of the workflow as a checkbox, numbered like the files of the run folder: `00 ingest-document`, `01 read-source`, `02 correct-text`, `03 scan-source`, `04 rebuild-structure`, `05 load-glossary`, `06 translate`, `07 localize-headings`, `08 refine-translation`, `09 format-formulas`, `10 scan-translation`, `11 verify-doses` and `12 export-docx`. The seven steps that always run (`ingest-document`, `read-source`, `scan-source`, `load-glossary`, `localize-headings`, `scan-translation`, `verify-doses`) are ticked and locked (the server always reads them as `true`); the field names are `step-<name>`. Unticking `correct-text` leaves the OCR cleanup out: the source is still read by `read-source`. Each LLM step also has its own collapsible box **LLM `<name>`** under Advanced with the fields Provider, Model, Effort and Temperature (`llm-<name>-provider`, `-model`, `-effort`, `-temperature`). The full table of steps is in the [workflow README](../../../tool-core/tool-doc-trans-tcm-core/README.md#choosing-the-steps).
