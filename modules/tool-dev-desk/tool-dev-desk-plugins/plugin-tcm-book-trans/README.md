# plugin-tcm-book-trans

Dev Desk plugin `tcm-book-trans`, using [tool-tcm-book-trans-workflow](../../../tool-core/tool-tcm-book-trans-workflow/README.md): converts, OCR-cleans, translates and refines medical (Dong y) documents with an LLM (`TcmBookTranslateTool`). Each run is archived (`RunArchiveUtils`).

Needs the LLM variables of the chosen provider (`DEV_DESK_DEFAULT_MODEL`, `*_API_KEY`) and the `TCM_CLAUDE_SKILL*` variables for the translate engine (see `dev.env`). It is the second step of the sample pipeline `tcm-book-zh-vi` (see [pipelines](../../README.md#tool-pipelines)).
