# plugin-tcm-book-trans

Dev Desk plugin `tcm-book-trans`, using [tool-tcm-book-trans-workflow](../../../java-tool/tool-tcm-book-trans-workflow/README.md): converts, OCR-cleans, translates and refines medical (Dong y) documents with an LLM (`TcmBookTranslateTool`). Each run is archived (`RunArchiveUtils`).

Needs the LLM variables of the chosen provider (`DOCTRANS_TRANSLATOR_PROVIDER`, `*_API_KEY`) and the `MEDDOC_*` variables for the translate engine (see `dev.env`). It is the second step of the sample pipeline `tcm-book-zh-vi` (see [pipelines](../../README.md#tool-pipelines)).
