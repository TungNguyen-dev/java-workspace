# plugin-med-doc-trans

Dev Desk plugin `med-doc-trans`, using [tool-med-doc-trans-core](../../../java-tool/tool-med-doc-trans-core/README.md): converts, OCR-cleans, translates and refines medical (Dong y) documents with an LLM (`MedDocTranslateTool`). Each run is archived (`RunArchiveUtils`).

Needs the LLM variables of the chosen provider (`DOCTRANS_TRANSLATOR_PROVIDER`, `*_API_KEY`) and the `MEDDOC_*` variables for the translate engine (see `dev.env`). It is the second step of the sample pipeline `med-doc-zh-vi` (see [pipelines](../../README.md#tool-pipelines)).
