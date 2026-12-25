# tool-doc-trans-tcm-core

A workflow (not a core library): it chains several tool cores into a multi-step process for Traditional Chinese Medicine textbooks. Its environment variables use the prefix `TCM_`: `TCM_LLM_*` choose the LLM per step, `TCM_CLAUDE_SKILL*` configure the claude-skill engine and `TCM_GLOSSARY_DIR` adds a [directory of glossaries](#load-glossary).

Translates Traditional Chinese Medicine documents, such as textbooks scanned from print and OCR'd, from Chinese into a target language (Vietnamese by default). It writes a DOCX and a report that lists what was fixed, what was skipped and what still looks suspicious.

Every LLM step (`correct-text`, `translate`, `refine-translation`, `format-formulas`) gets its own chat backend, an `LlmClient` (`java-ai`) or the Claude Code CLI (see [Choosing the LLM per step](#choosing-the-llm-per-step)); DOCX ↔ Markdown conversion comes from `java-document`. The module only uses `tool-doc-trans-core` for `LanguageCode`: the translation is not done by its `TextTranslator`, and results are cached per LLM answer and per step (see [Cache](#cache)).

## Workflow

```
source (.docx/.md/.markdown/.txt)
   │  ingest-document:      copy the input         ──► 00_source.<ext>              INTAKE
   ▼
   │  read-source:          read as text           ──► 01_read_source.md            INTAKE
   ▼
   │  correct-text:         OCR cleanup (LLM)      ──► 02_correct_text.md           PREPROCESS
   ▼
   │  scan-source:          suspicious text        ──► 03_scan_source.md            PREPROCESS
   ▼
   │  rebuild-structure:    structure the Chinese  ──► 04_rebuild_structure.md      PREPROCESS
   ▼
   │  load-glossary:        prepared term table    ──► 05_load_glossary.md          PREPROCESS
   ▼
   │  translate:            LLM, one section/call  ──► 06_translate.md              TRANSLATE
   ▼
   │  localize-headings:    Vietnamese labels (VI) ──► 07_localize_headings.md      TRANSLATE
   ▼
   │  refine-translation:   friendlier style (VI)  ──► 08_refine_translation.md     TRANSLATE
   ▼
   │  format-formulas:      formula layout (VI)    ──► 09_format_formulas.md        TRANSLATE
   ▼
   │  scan-translation:     suspicious text        ──► 10_scan_translation.md       QA
   ▼
   │  verify-doses:         compare the doses      ──► 11_verify_doses.md           QA
   ▼
   │  export-docx:          DOCX                   ──► 12_<name>_<language>.docx    PUBLISH
   ▼
   │  write-report (not a step, also runs when a step fails) ──► report.md
```

Each step belongs to a `core.Stage` (`intake`, `preprocess`, `translate`, `qa`, `publish`), shown next to its name in `report.md`. Writing `report.md` closes the run (`write-report`): it is not a step because it must also happen when a step fails.

Every step has a single job and is listed in [Choosing the steps](#choosing-the-steps), including the ones that always run. `write-report` is not a step.

`service.TcmTranslationService.run` runs the selected steps in order. Every run writes into its own folder, starts by copying the input there as `00_source.<ext>`, and every step writes a new numbered file, so a step never overwrites the result of an earlier one (see [Output files](#output-files)). `report.md` is always written.

### Choosing the steps

All 13 steps are always in the pipeline, in this order. Seven of them always run and cannot be selected (a step is skipped when it does not apply to the run, see the last column). The other six are selectable and all run by default.

| # | Step | Stage | Selectable | LLM | Output | What it does (and when it is skipped) |
| --- | --- | --- | --- | --- | --- | --- |
| 00 | `ingest-document` | `intake` | no, always runs | no | `00_source.<ext>` | Copies the input file into the run folder, unchanged. A failed copy is only logged |
| 01 | `read-source` | `intake` | no, always runs | no | `01_read_source.md` | Reads the source (`.docx`, `.md`, `.markdown`, `.txt`) as Markdown and checks that it has text (and Chinese text when a later step needs it) |
| 02 | `correct-text` | `preprocess` | yes | yes | `02_correct_text.md` | Cleans the OCR and spelling errors of the Chinese text with the LLM. Left out, the text stays as `read-source` read it. Dropped with the Claude skill, which repairs the OCR errors itself |
| 03 | `scan-source` | `preprocess` | no, always runs | no | `03_scan_source.md` | Scans the Chinese text for stray characters, cut-off paragraphs and suspicious herb doses, and lists the suspects in `report.md`. Skipped when no step needs Chinese text |
| 04 | `rebuild-structure` | `preprocess` | yes | no | `04_rebuild_structure.md` | Rebuilds the headings of the Chinese text (chapter, section, formula and `【...】` parts) and removes the learning objectives and the `文献摘要` / `病案` sections |
| 05 | `load-glossary` | `preprocess` | no, always runs | no | `05_load_glossary.md` | Loads the term table (built-in for `VI`, plus the optional `TCM_GLOSSARY_DIR` / `--glossary-dir` files and `--glossary` file) that `translate` adds to its prompt. Skipped for target `ZH`, without `translate`, or without a glossary |
| 06 | `translate` | `translate` | yes | yes | `06_translate.md` | Translates the document into the target language, one section per LLM call. The result is the raw translation |
| 07 | `localize-headings` | `translate` | no, always runs | no | `07_localize_headings.md` | Sets the Vietnamese section labels from the Chinese headings, adds `## Đại cương` and upper-cases the formula names. Skipped unless the target is `VI`, `translate` runs and `rebuild-structure` ran |
| 08 | `refine-translation` | `translate` | yes | yes | `08_refine_translation.md` | Rewrites the stiff Vietnamese translation into a friendlier, natural style (target `VI` only) |
| 09 | `format-formulas` | `translate` | yes | yes | `09_format_formulas.md` | Formats the formula sections of the Vietnamese translation with the LLM: the `Thành phần` table, `Phụ phương`, usage text (target `VI` only) |
| 10 | `scan-translation` | `qa` | no, always runs | no | `10_scan_translation.md` | Scans the translation for Chinese text that is still in the output. Skipped for target `ZH` or when nothing was translated |
| 11 | `verify-doses` | `qa` | no, always runs | no | `11_verify_doses.md` | Compares the doses of the translation with the Chinese text that `translate` received (see [Dose check](#verify-doses)). Never fails a gate. Skipped for target `ZH` or when `translate` did not run |
| 12 | `export-docx` | `publish` | yes | no | `12_<name>_<suffix>.docx` | Converts the last Markdown file of the run to the final DOCX |
| – | `write-report` | not a step | always, also when a step fails | no | `report.md` | Writes the report: steps, gates, LLM usage, suspects and the dose check |

Names used before this version are rejected (`Unknown step`) in `--steps` and in the old `--llm <step>=` flag (gone, see [Choosing the LLM per step](#choosing-the-llm-per-step)). The old `DOCTRANS_LLM_<STEP>` variables, the old `TCM_LLM_CLEAN_MARKDOWN`, `TCM_LLM_TRANSLATE_SEGMENTS` and `TCM_LLM_FORMAT_TRANSLATION` variables and the old dev-desk `step-*`/`llm-*` parameters are ignored, so the step falls back to the default LLM. Rename them (the prefix `DOCTRANS_LLM_` itself is now `TCM_LLM_`, see below):

| Old name | New name | Old variable | New variable |
| --- | --- | --- | --- |
| `load`, `convert-to-markdown` | `read-source` | | |
| `clean-markdown`, `text-correct`, `fix-ocr` | `correct-text` | `DOCTRANS_LLM_TEXT_CORRECT`, `DOCTRANS_LLM_FIX_OCR` | `TCM_LLM_CORRECT_TEXT` |
| `flag-source-issues` | `scan-source` | | |
| `structure-source` | `rebuild-structure` | | |
| `glossary` | `load-glossary` | | |
| `translate-segments` | `translate` | `DOCTRANS_LLM_TRANSLATE`, `TCM_LLM_TRANSLATE_SEGMENTS` | `TCM_LLM_TRANSLATE` |
| `polish-target` | `refine-translation` | `DOCTRANS_LLM_POLISH_TARGET` | `TCM_LLM_REFINE_TRANSLATION` |
| `format-translation`, `format-target` | `format-formulas` | `DOCTRANS_LLM_FORMAT_TARGET`, `TCM_LLM_FORMAT_TRANSLATION` | `TCM_LLM_FORMAT_FORMULAS` |
| `run-auto-qa`, `scan-target` | `scan-translation` | | |
| `convert-from-markdown`, `export` | `export-docx` | | |

A step that is not selected is skipped: it writes no file, and its number is left as a gap. Each step works on the output of the last step that ran, or on the loaded input when none ran. So you can start in the middle, for example give an already translated `.md` and run only `format-formulas,export-docx`.

Two things to know when steps are left out:

- `localize-headings` matches the translated headings to the Chinese headings of `rebuild-structure` in the same run. Without `rebuild-structure` it is skipped and the translation keeps its raw headings.
- Without `export-docx`, the report says so and points to the last Markdown file written.

### Quality gates

After every step that has a gate, `utils.QualityGateUtils` checks the output of that stage against the thresholds of `core.quality.GatePolicy`. When a gate fails, the run stops before the next stage: the files written so far stay in the run folder, `report.md` is written with every gate result, and a `QualityGateException` is thrown.

| Stage | Fails when | Default |
| --- | --- | --- |
| `read-source` | no text, or no Chinese text while `correct-text`, `rebuild-structure` or `translate` will run | at least 1 Han character |
| `correct-text` | text blocks are lost, or the share of Han characters kept drops (the LLM translated or cut the text) | kept ≥ 0.95 |
| `rebuild-structure` | no heading of level 1-3, or too many Han characters are lost | kept ≥ 0.80 (removed `文献摘要` and `病案` sections are not counted as lost) |
| `translate` | failed sections, block count outside the range, too many blocks still in Chinese (target other than `ZH`), or changed heading levels when `rebuild-structure` and `localize-headings` (VI) both run | 0 failed, ratio 0.8-1.25, ≤ 5% in Chinese |
| `refine-translation` | failed sections, block count outside the range, a changed number or level of headings, Chinese coming back | 0 failed, ratio 0.8-1.25 |
| `localize-headings` | fewer headings of level 1-3 than the raw translation | none |
| `format-formulas` | fewer headings of level 1-3, failed LLM calls, too many blocks still in Chinese | 0 failed calls |
| `export-docx` | the DOCX is missing, empty or has no text when read back | none |

A refine step that matches nothing is still only a warning in the report. Pass a custom policy through the Java API: `new TcmTranslationService(llmClient, new GatePolicy(...))`. From the command line a failed gate prints the report, then the reason, and exits with code 1.

### Pipeline engine

The steps run on `java-pipeline` (`tungnn.tutor.java.infra.pipeline`): every step is wrapped by a chain of interceptors, registered from the outermost to the innermost in `TcmTranslationService.pipelineFor`:

| Interceptor | Role |
| --- | --- |
| `SkipInterceptor` | Leaves a step that is not selected alone (the report shows `not selected`), otherwise applies `WorkflowStep.skipReason`: records the skip in the report and does not run the step |
| `MetricsInterceptor` (java-pipeline) | Logs start, end and error of the step and measures its time |
| `GateInterceptor` | After the step, records its quality gate and stops the run when the gate fails |
| `StepReportInterceptor` | Fills the entry of the step in `## Steps` (status, output, blocks, time, LLM usage) |
| `CheckpointInterceptor` | Reuses the cached output of the step, or stores it after the step ran (see [Cache](#cache)) |
| `FallbackInterceptor` | For `refine-translation` and `format-formulas`: when the step fails or its gate fails, the previous result is kept and the gate becomes a warning |
| `RetryInterceptor` (java-pipeline) | Runs `translate` again once, after 500 ms, when it fails with an I/O error; a gate failure or a bad setting is never retried. Only when the cache mode is `on` and the engine is `llm`, so the answers of the failed attempt come back from the cache; the Claude skill and session engines are never retried because a retry would pay for the whole translation again |

The shared values of a run (`PipelineState`, the outcome of the current step) are in the `PipelineContext` under the keys of `step.StepContextKeys`. Every `WorkflowStep` is a java-pipeline `PipelineStep`, so it is added to the `Pipeline` as is.

`TcmTranslationService` only declares the steps, in order, with `new <Name>Step(...)`: all 13 are always in the pipeline, and each `WorkflowStep` decides for itself whether it runs (`selected`) and why it skips (`skipReason`: target language, a missing translation, no glossary, no source to compare with). The one rule that depends on the engine lives in `service.StepSelection`: with the Claude skill `correct-text` and `refine-translation` are dropped, with the Claude session or a Claude chat for `translate` only `refine-translation` is. A dropped step is reported as skipped, and a request where nothing is left to run is rejected before a run folder is created. The LLM clients and translators of the steps are created lazily, and only for the steps that are selected (`WorkflowStep.prepare`, before the first step runs), so a step that is not selected never needs its API key or settings, while a selected step with a missing key stops the run before any step.

### read-source

`SourceMarkdownUtils.toMarkdown` (java-document) reads `.docx` (through the DOCX → Markdown converter) and `.md`, `.markdown` or `.txt` (read as Markdown), and the step writes the result as `01_read_source.md`. Any other extension fails the run (the report is still written). The step always runs and does no cleanup: its gate fails when the source has no text, or no Chinese text while `correct-text`, `rebuild-structure` or `translate` will run.

### correct-text

The cleanup is left out when `correct-text` is not selected or when the translation uses the [Claude skill engine](#claude-skill-engine): the text stays as `read-source` read it and the report shows the step as `not selected` or `skipped`. The step output is cached by the input document, the prompt and the LLM.

The dev-desk parameters are `step-correct-text` and `llm-correct-text-provider`, `-model`, `-effort`, `-temperature`; the environment variables are `TCM_LLM_CORRECT_TEXT_PROVIDER`, `_MODEL`, `_EFFORT`, `_TEMPERATURE`.

`core.markdown.OcrCleaner.clean`:

1. Normalizes the text with `MarkdownRefinerUtils.forSource()`.
2. Turns ordered lists into plain paragraphs, keeping the numbers as `1、...`. A paragraph that starts with `1.` would be parsed back as a list; `1、` stays a paragraph, so the translation sees it as normal text. After the translation the numbers are restored to `1. ...`.
3. Sends every non-empty heading and paragraph to the LLM through `MarkdownTextCorrector` (`tool-text-correction-core`) with the `ZH_OCR` prompt `prompts/ocr-correct-chinese.md`, up to 5 blocks at a time.
4. Keeps the corrected blocks and records each changed block as a `CorrectionFix` (block index, before, after).

Then `utils.SuspiciousTextUtils.scanSource` flags stray characters left after cleanup, paragraphs that look cut off, and herb composition lines with suspicious doses.

### rebuild-structure

`core.markdown.FormatPipelineUtils.rebuildStructure` works on the Chinese document, whose layout is stable and does not depend on the translation:

- merges `第N章` and the next paragraph into the chapter title (`#`), only when that paragraph looks like a name (short, no punctuation or leading number);
- removes the learning objectives under the chapter title: a run of short paragraphs numbered 1, 2, 3, ... Anything else (for example `3.5g ...`) is kept;
- turns `第N节 ...` paragraphs into `##` headings;
- turns the paragraph before `【组成】` into a `###` formula heading;
- turns every `【...】` paragraph into a `####` heading plus its content;
- removes the `#### 文献摘要` and `#### 病案` sections (up to the next heading of level 4 or higher). Their Han characters are left out of the retention base of the `rebuild-structure` gate and shown as `removed Han` in its metrics.

Each step is wrapped by `safe(...)`: if a step throws, it is skipped, the document is left unchanged, and the step and the reason are listed in the report. The structure steps are also reported when they match nothing, so a layout the pipeline does not recognise is not silent.

### load-glossary

`core.glossary.GlossarySource` loads a prepared `Glossary` before `translate` (not for target `ZH`, only when `translate` is selected). It always runs and cannot be selected. There is no LLM call. The implementations are `ClasspathGlossarySource` (every built-in glossary file under `glossary/`), `FileGlossarySource` (`--glossary <file>`), `DirectoryGlossarySource` (every glossary file of a directory, see below) and `CompositeGlossarySource` (merges several sources, the later one wins per term). A database or vector-search source can implement the same interface later.

The prompts under `prompts/` only hold general rules: the terms (formula, herb and book names, fixed section labels, ancient units, the "bài thuốc" rule) live in the glossary, and the Vietnamese style rules in `prompts/translate-tcm-text.vi.md`, which is added to the translate prompt for target `VI`.

For target `VI` the built-in glossaries are always loaded first: every `.csv`, `.tsv` and `.md` file under `src/main/resources/glossary/`, sub-folders included, in the order of their relative path (a later file wins), with hidden files and folders ignored. A sub-folder therefore overrides `glossary/glossary.csv`, which must exist because the folder is located through it. The files of the external glossary directory are merged on top of them, then the `--glossary` file; when a term appears in several sources, the rows of the later one replace every earlier row of that term. For other targets only the directory and the `--glossary` file are used, and without both the step is skipped.

The directory is set with `--glossary-dir <dir>` (CLI) or `TCM_GLOSSARY_DIR`; the option wins over the variable. The CLI reads the variable from the environment only; in Dev Desk it can also come from Vault or `llm.properties`. Use an absolute path: `~` is not expanded. The directory is scanned recursively for `.csv`, `.tsv` and `.md` files in the order of their relative path (a later file wins), and hidden files and folders are ignored. A missing directory stops the run.

File formats (UTF-8):

- `.csv` / `.tsv`: header `source,target[,context]`, one entry per row.
- `.md`: a table `| source | translation | context |`; the header and `---` rows are ignored.

`context` is optional and describes where the translation applies. The same source term may appear in several rows with different contexts.

```csv
source,target,context
石膏,Thạch cao,
白虎汤,Bạch hổ thang,tên phương
生地,Sinh địa,vị thuốc
```

`translate` then adds to its system prompt, for each section, only the entries whose source term appears in that section (the longest term wins, so `生石膏` does not also match `石膏`). When a term has several rows, all of them are listed with their context and the LLM picks the one that fits. `05_load_glossary.md` lists the entries found in the document for review.

### translate

This section describes the default `llm` engine; see [Claude skill engine](#claude-skill-engine) for the other one.

`core.translate.LlmMarkdownTranslator` splits the document into sections and sends each section to `LlmClient.chat` as one long Markdown text:

- a section starts at every heading of level 1 to 3 (for example one formula = `###` with its `####` parts). A `###` formula section is sent whole (up to 15000 characters, then split at its `####` sub-headings); any other section longer than 4000 characters is split again between blocks;
- up to 5 sections are translated at the same time, and the results are put back in order;
- the system prompt is `prompts/translate-tcm-text.md`, with the target language filled in. It asks the model to keep the Markdown structure, the numbering and the dose units, and, for target `VI` (`translate-tcm-text.vi.md`), to transliterate quoted classics into Sino-Vietnamese instead of translating them;
- if a call fails or answers nothing, that section is kept in the original language, and the report counts it and shows the first error. If the answer changes the heading levels, the section is kept but the report gets a warning, because the section labels of `format-formulas` rely on the same headings;
- list numbers are normalised to plain `1. text` paragraphs.

### localize-headings

`core.markdown.FormatPipelineUtils.localizeHeadings` runs on the raw translation (target `VI` only, and only when `translate` and `rebuild-structure` ran in the same run). It always runs and cannot be selected, and there is no LLM call. It is a `core.markdown.MarkdownPipeline` of `core.markdown.MarkdownAction` steps that:

- set the section labels from a fixed dictionary, matching the k-th `####` heading of the translation to the k-th `####` heading of the Chinese source (`relabelHeadings`). If the number of `####` headings, overall or per section, differs, the step is skipped and the reason is reported;
- add `## Đại cương`, turn ordered lists into paragraphs and upper-case the formula names;
- normalize the text with `MarkdownRefinerUtils.defaultMedical()`.

| Source label | Vietnamese label |
| --- | --- |
| 组成 | Thành phần |
| 用法 | Cách dùng |
| 功用 | Công dụng |
| 主治 | Chủ trị |
| 方解 | Giải nghĩa bài thuốc |
| 运用 | Vận dụng lâm sàng |
| 附方 | Phụ phương |

### refine-translation

`core.translate.LlmMarkdownPolisher` runs on the translated document (target `VI` only). It reuses the section chunking, the concurrency and the "keep the section on failure" rule of `translate`, with the system prompt `prompts/polish-vietnamese.md`: rewrite stiff, word-by-word sentences into natural modern Vietnamese for students and practitioners, keeping the facts, the Hán-Việt terms, the doses and the Markdown structure. The step must not change the headings, because `format-formulas` sets the section labels from the Chinese headings by position; a changed heading level fails the gate. Sections whose call fails are kept as translated and listed in the report.

### format-formulas

`core.markdown.FormatPipelineUtils.formatFormulas` runs on the translated document (target `VI` only), after `localize-headings` and `refine-translation`. It is a `core.markdown.MarkdownPipeline` of `core.markdown.MarkdownAction` steps that use the LLM to turn `Thành phần` into a table, normalize `Phụ phương`, and rewrite `Cách dùng` as modern usage instructions. When one call fails, that formula is kept unchanged and the next one goes on; the failure is reported with the formula name. It then normalizes the text and turns the `Cách dùng` section into the line `* Lưu ý cách dùng: ...`.

### scan-source and scan-translation

`utils.SuspiciousTextUtils.scanSource` flags stray characters left after the cleanup, paragraphs that look cut off, and herb composition lines with suspicious doses. `scanTranslation` flags Chinese text that is still in the translation (skipped when the target is `ZH`). Each step writes a copy of the document it scanned, and the suspects in `report.md` refer to its block numbers.

### verify-doses

`utils.DoseCheckUtils` compares the translation with the Chinese text that `translate` received, without an LLM. It reads every number that sits next to a dose unit (`克`, `g`, `钱`, `两`, `分`, `枚`, `片`, `斤`, `ml` and their Vietnamese forms such as `chỉ`, `lạng`, `cân`; Chinese numerals and `半` / `nửa` are understood, and ranges give two numbers). The documents are split at the `###` headings and compared section by section as a multiset of numbers; when the two documents do not have the same number of `###` sections, the whole document is compared at once. The units are not converted, so a translation must keep the numbers of the source.

The step always runs and cannot be selected or configured. It writes the result as `11_verify_doses.md` and into the `## Dose check` section of `report.md`: the sections that differ, and a line near the top of the report when there are any. It never fails or warns a gate and never stops the run. It is skipped when `translate` did not run in the same run or the target is `ZH` (the report reads "Not run"), and reads "Could not run" when the comparison itself throws.

### export-docx

`MarkdownDocxConverterUtils` converts the last Markdown file of the run to DOCX.

## Output files

Each run creates its own folder `<out>/<yyyyMMdd_HHmmss>/` (a suffix `_1`, `_2`, ... is added if the name is already taken). Every step that runs writes a new file, so you can open any step and compare it with the next one. `<name>` is the source file name without its extension.

| File | Written by | Content |
| --- | --- | --- |
| `00_source.<ext>` | `ingest-document` | Copy of the input file, unchanged (a failed copy is only logged) |
| `01_read_source.md` | `read-source` | Source converted to Markdown (for a `.md`, `.markdown` or `.txt` source, the parsed document), still in Chinese and with its OCR errors |
| `02_correct_text.md` | `correct-text` | The text after the OCR cleanup, still in Chinese. Not written when the step is left out |
| `03_scan_source.md` | `scan-source` | Copy of the Chinese document that was scanned. The suspects in `report.md` refer to its block numbers |
| `04_rebuild_structure.md` | `rebuild-structure` | Chinese source after the structure refine. This is the file that gets translated |
| `05_load_glossary.md` | `load-glossary` | Glossary of the names used for the translation (not the document: later steps ignore it) |
| `06_translate.md` | `translate` | Raw translation |
| `07_localize_headings.md` | `localize-headings` | Translation with the Vietnamese section labels and `## Đại cương` |
| `08_refine_translation.md` | `refine-translation` | Translation after the style edit |
| `09_format_formulas.md` | `format-formulas` | Translation after the formula formatting |
| `10_scan_translation.md` | `scan-translation` | Copy of the translation that was scanned. The suspects in `report.md` refer to its block numbers |
| `11_verify_doses.md` | `verify-doses` | The dose check: the sections whose doses differ from the source (also in `report.md`) |
| `12_<name>_<suffix>.docx` | `export-docx` | Final DOCX. Suffix: `tieng_Viet` (VI), `tieng_Anh` (EN), `tieng_Nhat` (JA), `tieng_Trung` (ZH) |
| `report.md` | always | Report: steps, quality gate results, a `## Steps` section with one entry per step (status, output file, block counts, time, gate, details and LLM usage), a `## Dose check` section, run folder, target language, sections translated and failed, OCR fixes, skipped refine steps, translation warnings and suspicious text (for the target `VI`, this includes any remaining `tễ`, which should read `bài thuốc`). Each suspect names the file its block number refers to. When the run fails, the report is still written with `Output: none` and the error |

The numbers are fixed per step, so a step that did not run leaves a gap.

## Packages

Root package: `tungnn.tutor.java.tool.doctrans.tcm`. The code is split into layers, and a layer only imports the layers below it (checked by `LayerDependencyTest`):

| Layer | May import |
| --- | --- |
| `util` | `util` |
| `core` | `util` |
| `step` | `core`, `util` |
| `service` | `step`, `core`, `util` |
| root (`TcmDocTransApp`) | everything |

| Package | Purpose |
| --- | --- |
| root | `TcmDocTransApp`, the command-line entry point |
| `service` | The public API: `TcmTranslationService` (declares the steps and runs them), `TcmTranslationRequest`, `TcmTranslators`, `TcmRunException`, `StepSelection` (steps dropped by the engine), `TcmSetup` (LLM defaults and request setup for applications), `RunFailureUtils`, and `StepChats` (per-step LLM wiring; specs are resolved by `core.ChatSpecUtils`). Chats are java-ai `ConfiguredChat`s. Clients, `LlmSettings`, usage metering and the `claude` provider live in java-ai |
| `service.report` | `TcmRunReport`, `TcmBatchReport`, `StepReport`, `StepStatus`: the content of `report.md` |
| `service.pipeline` | The interceptors that wrap every step (see [Pipeline engine](#pipeline-engine)), `StepRecorder` and `StepCaching` |
| `step` | One `WorkflowStep` per step (`ingest-document`, `read-source`, `correct-text`, `scan-source`, `rebuild-structure`, `load-glossary`, `translate`, `localize-headings`, `refine-translation`, `format-formulas`, `scan-translation`, `verify-doses`, `export-docx`), the shared `PipelineState` and `StepContextKeys` |
| `core` | The domain: `StepId`, `Stage`, `TranslationEngine`, `StepLlmOptions` (the LLM settings given by the CLI or the form: a default and one `LlmOptions` per LLM step), `StepModels`, `ChatSpecUtils`, `StepOverridesUtils` (per-step LLM choices typed by the user), and the packages below |
| `core.cache` | `StepCache`, `FileStepCache`, `CachedStep`, `CachedBlock`, `StepSnapshot`: the per-step answers kept between runs |
| `core.glossary` | `GlossarySource` and its sources (`ClasspathGlossarySource`, `FileGlossarySource`, `DirectoryGlossarySource`, `CompositeGlossarySource`), `GlossarySourceUtils`, `GlossaryFormatUtils` (`Glossary` and `GlossaryEntry` live in `tool-doc-trans-core`): the prepared term table used by `translate` |
| `core.translate` | The `TcmTranslator`s (each a `DocumentTranslator`): `LlmMarkdownTranslator` (through `TextChat`, section by section) and `ClaudeSkillTranslator` |
| `core.markdown` | `MarkdownActionUtils`, `MarkdownRefinerUtils`: medical/Vietnamese/Chinese Markdown rules. `OcrCleaner` (medical normalization, then LLM OCR correction from `tool-text-correction-core`) and `FormatPipelineUtils` (the structure recipe for the Chinese text and the refine recipe for Vietnamese) build on them. Generic `MarkdownAction`, `MarkdownPipeline`, `MarkdownRefiner`, `MarkdownTransformUtils` live in java-document |
| `core.quality` | `GatePolicy`, `GateResult`, `QualityGateException`: the quality gate of each stage; `Suspect`, `DoseMismatch`: the results of the checks that detect text and doses that need a manual check; `QualityGateUtils`, `DoseCheckUtils`, `SuspiciousTextUtils` |
| `util` | Helpers that know nothing about the domain: `ErrorUtils`, `SectionDetailsUtils`, `StepDetailsUtils`, `StepFilesUtils` |

## Prompts

Stored in `src/main/resources/prompts/`.

| File | Used by |
| --- | --- |
| `ocr-correct-chinese.md` | `OcrCleaner` (`correct-text`) |
| `translate-tcm-text.md` | `LlmMarkdownTranslator` (`translate`) |
| `polish-vietnamese.md` | System prompt of the `refine-translation` step |
| `format-ingredients-table.md` | `Thành phần` section of `FormatPipelineUtils` (`format-formulas`) |
| `format-variant-formulas.md` | `Phụ phương` section of `FormatPipelineUtils` (`format-formulas`) |
| `format-usage-instructions.md` | `Cách dùng` section of `FormatPipelineUtils` (`format-formulas`) |

## Usage

### Run the tool

You need Java 25, Maven, and an API key for the LLM provider in an env file.

**1. Configure the provider.** `dev.env` at the repo root (copy `.env.example` if you do not have it yet) must contain the key of the provider you use. The app has no default LLM: set `DEV_DESK_DEFAULT_PROVIDER` and `DEV_DESK_DEFAULT_MODEL` (or `TCM_LLM_DEFAULT_PROVIDER` and `_MODEL`, or pass `--provider` and `--model`):

```
DEV_DESK_DEFAULT_PROVIDER=deepseek
DEV_DESK_DEFAULT_MODEL=deepseek-v4-flash
DEEPSEEK_API_KEY=...
```

**2. Build once** (and again after you change another module), from the repo root. This installs the modules that this one depends on:

```
mvn -DskipTests install -pl modules/tool/tool-core/tool-doc-trans-tcm-core -am
```

**3. Run** from the repo root. Load the env file into the shell first, then start the app with `exec:exec` (the app's `main` is not public, so `exec:java` cannot start it):

```
set -a; source dev.env; set +a

mvn -q -pl modules/tool/tool-core/tool-doc-trans-tcm-core compile exec:exec \
  -Dexec.executable=java -Dexec.workingdir="$PWD" \
  -Dexec.args="-cp %classpath tungnn.tutor.java.tool.doctrans.tcm.TcmDocTransApp \"storage/book/Chương 3.docx\" --lang VI --out storage/book/out"
```

**Or run the jar.** Build the self-contained jar, from the repo root:

```
mvn -DskipTests package -pl modules/tool/tool-core/tool-doc-trans-tcm-core -am
```

This writes `modules/tool/tool-core/tool-doc-trans-tcm-core/target/tool-doc-trans-tcm-core-0.0.1-SNAPSHOT-all.jar`. Run it from the repo root, after loading the env file:

```
set -a; source dev.env; set +a

java -jar modules/tool/tool-core/tool-doc-trans-tcm-core/target/tool-doc-trans-tcm-core-0.0.1-SNAPSHOT-all.jar \
  "storage/book/Chương 3.docx" --lang VI --out storage/book/out
```

The arguments are the same as in "Command line" below, written as normal shell arguments (no `-Dexec.args`). Relative paths resolve from the current folder. The jar can be copied anywhere; it only needs Java 25 and the env variables.

Notes:

- Everything after `TcmDocTransApp` inside `-Dexec.args` is the application's own arguments (see the table below). Put a path with spaces in `\"...\"` as above.
- `-Dexec.workingdir="$PWD"` makes relative paths (the input and `--out`) resolve from the repo root; without it they resolve from the module folder.
- The result is in `<out>/<yyyyMMdd_HHmmss>/`; the report is also printed to the console. Without `--out`, the run folder goes next to the input file.
- A real run makes billed LLM calls. To check the setup without any call, run only the `export-docx` step: `--steps export-docx`.
- Alternatively, run `TcmDocTransApp` from the IDE with the same program arguments, and set the env variables of `dev.env` in the run configuration.
- The same workflow is available in the dev-desk app as the "TCM Book Translator" tool (plugin `plugin-tcm-book-trans`); see "Run dev-desk" in the root `README.md`.

### Command line

Arguments of `TcmDocTransApp`:

```
TcmDocTransApp <input.docx|md|txt>... [--lang VI] [--out dir] [--steps correct-text,rebuild-structure,translate,refine-translation,format-formulas,export-docx] [--no-refine] [--glossary file.csv|tsv|md] [--glossary-dir dir]
```

| Option | Default | Meaning |
| --- | --- | --- |
| `--lang` | `VI` | Target language code (`VI`, `EN`, `JA`, `ZH`, ...) |
| `--out` | folder of the first input file | Directory that holds the run folders |
| `--steps` | all steps | Comma separated steps to run |
| `--no-refine` | refine on | Removes `rebuild-structure`, `refine-translation` and `format-formulas` from the steps |

Several inputs can be given before the first option. They run one after another into `<out>/batch_<timestamp>/NN-<name>/<timestamp>/`, with a `batch-report.md` in the batch folder. A failed file does not stop the others, and the exit code is 1 when any file failed. A step selection that cannot run is rejected before the batch starts. Running out of memory stops the batch, and `batch-report.md` then lists the files that did not run.

Argument examples (put them after `TcmDocTransApp` in `-Dexec.args`, or after the jar path):

```
# everything
"Chương 3.docx"

# only clean the OCR and look at 02_correct_text.md
"Chương 3.docx" --steps correct-text

# translate an already cleaned file, no DOCX
02_correct_text.md --steps rebuild-structure,translate,format-formulas

# two chapters in one batch
"Chương 3.docx" "Chương 4.docx"

# translate to English, without the refine steps
"Chương 3.docx" --lang EN --no-refine
```

A missing option value, an unknown language code or an unknown step prints the reason and the usage, and exits with code 1. A failed quality gate also exits with code 1 (after printing the report) (with `exec:exec`, Maven then reports "Command execution failed", which is expected).

### Java API

```java
var service = new TcmTranslationService(llmClient);
var report = service.run(new TcmTranslationRequest(
        Path.of("book.docx"), LanguageCode.VI, Path.of("out"), StepId.all()));
System.out.println(report.render());
```

`TcmTranslationRequest` takes the set of steps (`null` means all of them). The report's `runDir()` is the folder of this run, `outputDocx()` is `null` when `export-docx` did not run, and `finalFile()` is the last file written. The same service is used by the `TcmDocTransTool` in `plugin-tcm-book-trans` (dev-desk): it has one boolean `step-<name>` parameter per step, locked on for the steps that always run (for example `step-translate=false`), and it writes the run folders under `<dataDir>/runs/` and keeps them. When `export-docx` is not selected it returns the last Markdown file instead of a DOCX.

`service.runAll(sources, template)` runs one request per source, taking every other setting from the template, and returns a `TcmBatchReport`. In dev-desk, uploading more than one file uses it and returns a single zip.

## Configuration

The app reads the provider from the environment:

| Variable | Purpose |
| --- | --- |
| `DEV_DESK_DEFAULT_PROVIDER`, `DEV_DESK_DEFAULT_MODEL` | Default LLM provider and model, e.g. `deepseek` and `deepseek-v4-flash`; optional `DEV_DESK_DEFAULT_EFFORT`, `DEV_DESK_DEFAULT_TEMPERATURE`. No default: a step without any model fails |
| Provider key, e.g. `DEEPSEEK_API_KEY` | API key for the chosen provider |

See [java-ai](../../../java/java-infra/java-composite/java-ai/README.md#configuration) for the provider options.

## Extending the refine pipeline

Add a step in `FormatPipelineUtils.vietnamese`:

```java
.step("Describe the step", safe(skipped, "short name", MarkdownTransformUtils.renameHeading(4, "Old", "New")))
```

For an LLM-based step, use `MarkdownActionUtils.llmSection(headingText, level, llmClient, prompt, onError)` with a new prompt file in `prompts/`.

## Claude skill engine

A skill for `translate` (CLI: `--translate-provider claude-cli --translate-model claude-opus-5.6 --translate-effort high --skill dich-sach-dong-y`, dev-desk: provider `claude-cli` and the **Skill name** or **LLM translate skill name** field, or the variable `TCM_CLAUDE_SKILL`, Java: `request.withTranslationEngine(TranslationEngine.CLAUDE_SKILL)`) replaces the chunked LLM translation: the Claude Code CLI runs the skill once on the whole document. Without a skill or a [session](#claude-session-engine) the engine is `llm`. The model and effort come from the same settings (`medium` when no effort is set). The glossary found in the document is added to the skill prompt (Markdown and text only).

- `correct-text` and `refine-translation` are always skipped, while `load-glossary` still runs and the glossary entries found in the document are appended to the skill's system prompt (office documents are not matched). `correct-text` and `refine-translation` are skipped because the skill repairs the OCR errors and its translation needs no polishing. `report.md` lists both as skipped; `read-source` still reads the source. The other selected steps run as usual, and `format-formulas` still uses the LLM chosen for it.
- `LOG_LEVEL=DEBUG` logs the command, the prompt and the appended system prompt of every Claude CLI call. They can hold document text, so keep such logs private.
- The step writes `source.md` and the translation into `<run folder>/claude-skill/`, and the short report of the skill into `claude_skill_report.md`.
- The cost and tokens are shown in the `LLM usage` section of `report.md`, but are not part of the totals, including the batch total.
- The result is cached like every step. The cache does not notice a change of the installed skill; use `--cache refresh` after editing it.
- The skill merges lines broken by OCR, so the block ratio of the `translate` quality gate (0.8-1.25) can fail on very broken sources.

Requirements: the `claude` CLI is logged in and the skill is installed in the user settings (`~/.claude/skills`). The run is unattended and lets Claude read files, write inside its work folder and run `python3`, so only translate documents you trust. Your user settings apply to the run as well (allow rules, hooks, `~/.claude/CLAUDE.md`). Denied tool calls are reported in the step details of `report.md`.

| Variable | Default | Meaning |
| --- | --- | --- |
| `TCM_CLAUDE_SKILL` | unset | Skill name, for example `dich-sach-dong-y` or a namespaced one. When set and the translate provider is `claude-cli`, it selects the skill engine; `--claude-session` wins over it, and other providers ignore it. A skill given by `--skill` or the dev-desk **Skill name** field wins over it, and **LLM translate skill name** wins over **Skill name** |
| `TCM_CLAUDE_SKILL_FILE` | unset | Path of a `SKILL.md` passed as system prompt instead of calling the skill by name |
| `TCM_CLAUDE_SKILL_TIMEOUT_SECONDS` | `3600` | Time limit for one document |
| `TCM_CLAUDE_SKILL_MAX_TURNS` | none | `--max-turns` of the skill run; `CLAUDE_CLI_MAX_TURNS` does not apply to it |
| `CLAUDE_CLI_PATH` | `claude` | CLI used for the run; the model and effort come from the translate settings |

The old variables `MEDDOC_*` and the CLI flag `--translate-engine` are gone and ignored. The providers `claude-chat`, `claude-session` and `claude-skill` are rejected: use `claude-cli`, with `--claude-session` or `--skill <name>`. The old `--llm`, `TCM_LLM_DEFAULT`, `TCM_LLM_<STEP>`, `CLAUDE_CLI_EFFORT` and `TCM_CLAUDE_SKILL_EFFORT` are rejected with the name to use instead. In dev-desk the `TCM_LLM_*` variables do not apply, the form fields do.

## Claude session engine

`--claude-session` (dev-desk: the **Claude session** or **LLM translate Claude session** field, Java: `request.withTranslationEngine(TranslationEngine.CLAUDE_SESSION)`) with the `claude-cli` translate provider sends the sections one after another in a single Claude CLI session per document. `refine-translation` is skipped. Limits: [Claude session engine debt](#claude-session-engine-debt).

## Choosing the LLM per step

Each LLM step has its own client, and you choose it with four separate values (`java-ai`): the **provider** (`deepseek`, `google-genai`, `anthropic`, `ollama`, `claude-cli` (the `claude -p` command line, which uses a Claude Code login and no API key, one independent command per request), ...), the **model** (a key of `LlmModel` that the provider runs, e.g. `deepseek-v4-flash`, `gemini-3.6-flash`, `claude-sonnet-5.6`, `qwen3-4b`), an optional **effort** (`low`, `medium`, `high`, `xhigh` or `max`, only for the models that take one) and an optional **temperature**. Provider and model are required, there is no default model, and a combination the provider cannot run is rejected. `claude-sonnet-5.6` with `--effort low` sets the effort of the default; the Claude CLI providers use `medium` when none is set. A model that is not in `LlmModel` has to be added there first.

With `claude-cli` for `translate`, `--skill <name>` selects the [Claude skill engine](#claude-skill-engine) and `--claude-session` the [Claude session engine](#claude-session-engine). They cannot be used together, and another translate provider rejects both.

```
java -jar tool-doc-trans-tcm-core-*-all.jar book.docx \
    --provider deepseek --model deepseek-v4-flash \
    --translate-provider claude-cli --translate-model claude-sonnet-5.6 --translate-effort medium \
    --refine-translation-provider google-genai --refine-translation-model gemini-3.6-flash
TCM_LLM_TRANSLATE_PROVIDER=claude-cli TCM_LLM_TRANSLATE_MODEL=claude-sonnet-5.6 java -jar ... book.md --steps translate,export-docx
```

Each of the four fields is resolved on its own, and the first value found wins: `--<step>-<field>` (`--translate-model`), then `TCM_LLM_<STEP>_<FIELD>` (`CORRECT_TEXT`, `TRANSLATE`, `REFINE_TRANSLATION`, `FORMAT_FORMULAS`; fields `PROVIDER`, `MODEL`, `EFFORT`, `TEMPERATURE`), then the default. The default is `--<field>`, then `TCM_LLM_DEFAULT_<FIELD>`, then `DEV_DESK_DEFAULT_<FIELD>`. A step that sets only the effort keeps the provider and model of the default. With no provider and model anywhere, a step without its own LLM fails. The other steps do not use an LLM and cannot be configured.

The dev-desk tool differs: each step uses its `llm-<step>-provider`, `-model`, `-effort` and `-temperature` fields, else the **LLM** fields of the form. `TCM_LLM_DEFAULT_*` and `TCM_LLM_<STEP>_*` do not override the form. API keys, base URLs and model names still come from the environment or `llm.properties`.

When the `translate` step uses Claude (the `claude-cli` or `anthropic` provider), the `refine-translation` step is always skipped, even when it is selected with `--steps` or configured with `--refine-translation-provider`. This rule has priority over every other setting, applies whatever the steps of the run are, and is written in the skipped list of `report.md`. Running only `--steps refine-translation` in that case fails because nothing is left to run.

A client is created only when its step runs, so a missing API key only matters for the steps that need it. With `--steps translate,export-docx --translate-provider claude-cli --translate-model claude-sonnet-5.6`, no API key is needed at all.

Claude CLI calls run in an empty working directory with no tools, MCP servers, slash commands or user settings, so `CLAUDE.md` files and hooks do not reach the prompt. Every section is one call: the prompt is the system prompt, the Markdown section goes through stdin, and the reply is read from the JSON output.

| Variable | Default | Purpose |
| --- | --- | --- |
| `CLAUDE_CLI_PATH` | `claude` | Path of the executable, needed when it is not on the `PATH` (IDE launches on macOS) |
| `CLAUDE_CLI_TIMEOUT_SECONDS` | `600` | Timeout of one call, the process is killed after it |
| `CLAUDE_CLI_MAX_TURNS` | none | `--max-turns` of one call |
| `CLAUDE_CLI_CONCURRENCY` | `2` | Parallel Claude CLI calls; keep it low for subscription rate limits |

Each run lists the calls and tokens (input, cache, output, thinking) of every step that uses an LLM, with any backend, in its entry of the `## Steps` section and in the `## LLM usage` section of `report.md` (with a total), and in the log. The cost is only known for `claude`; other backends show `$n/a`, and a provider that returns no usage data shows `tokens not reported by provider`. `in` always includes the cached tokens, `cache` is the part of it that was read from the cache. A call that fails after the model ran (for example a `claude` answer cut at `max_tokens`) is counted as failed with its tokens and cost; a call that throws before any answer, or a backend API error, has no usage data. A step that fails still shows the usage of its calls. A real section measured on `sonnet` with `medium` effort costs about a third of `opus` with `high` effort and uses no thinking tokens.

A failed call (usage limit, timeout, refusal, truncation at `max_tokens`) is a failed section: the original text is kept and the quality gate of that step stops the run.

## Cache

A run reuses the work of earlier runs at two levels, both under `<outputDir>/.cache` (the dev-desk plugin uses `<dataDir>/cache`):

- `llm/<step>/`: one file per LLM answer, keyed by the model, the system prompt and the text sent. A run that failed halfway only asks for the missing answers. The folder keeps the name the step had before it was renamed (`text-correct`, `translate`, `polish-target`, `format-target`, see `StepId.cacheNamespace`), so the answers paid for earlier are still used.
- `steps/<step>/`: the output of `correct-text`, `translate`, `refine-translation` and `format-formulas`, keyed by the input document, the model, the prompts, the glossary and the gate policy. It is stored only when the gate passed and no section failed.

Choose the mode with `--cache on|off|refresh` (default `on`). `refresh` asks the LLM again and stores the new answers; use it when a cached answer is wrong, for example after a quality gate failed on LLM output. Steps whose model cannot be identified (a custom `StepChats` without labels) are not cached.

If a code change alters the output of a cached step without changing its prompt, bump `VERSION` in `service.pipeline.StepCaching`. It was bumped to `2` when the steps were renamed, because a cached step stores the gate with the old step name. The LLM answers of the `llm` engine are not affected; a translation made by the Claude skill or session engine lives only in the step cache, so the next run of such a document translates again..

## Technical debt

Known gaps and shortcuts, to be handled later. They are grouped by area, with the reason each one matters.

### Claude session engine debt

The engine translates section by section, one after another, in a single Claude CLI session per document (`ClaudeCliSession.turn`, `ClaudeCliSession`, `ClaudeCliSessionChatModel` (java-ai), `LlmMarkdownTranslator.session`). `TcmTranslators` (package `service`) owns the choice of engine: the steps an engine drops, the translate step runner, the session lifecycle, the section counters and the usage line. Each translator builds its own step cache key (`cacheKey`); polishing is `LlmMarkdownPolisher`. `CLAUDE_CLI_MAX_TURNS` applies to this engine too: it limits each section call (not the whole session), and a section that hits it is kept untranslated while the session restarts.

- **Context limit is unverified.** It is not known whether `claude -p` compacts the context itself when a long document fills it, or fails. Only a 4-section file was tried. Today a failed turn restarts the session, so the remaining sections lose the earlier context, and the failed section is kept as the original. Try a large document, then decide between compacting, splitting the document or rotating the session at a size limit.
- **A restart drops all context.** After a failure the new session starts empty, so terms chosen earlier can drift. Consider re-sending a short summary or the terms already used.
- **Strictly sequential.** Sections cannot run in parallel inside one session, so a large document is much slower than the `llm` engine (concurrency 2 to 5). Splitting a document across several sessions is the only way to get parallelism back.
- **No per-section cache.** The session engine bypasses `ChatCacheAdvisor`, because a cache hit would skip a turn and leave the session without that section. A run that failed halfway translates everything again; only the step-level cache applies.
- **The cost depends on CLI behavior.** `total_cost_usd` is the total of the session so far, so `ClaudeCliSessionChatModel` reports the difference between turns. If the CLI changes this, the cost in the report becomes wrong.
- **Session files are removed by scanning `~/.claude/projects/*`** for `<session id>.jsonl` (`ClaudeCliSession.close`). If the CLI changes where it stores sessions, files are left behind silently. A crash before `close` also leaves them.
- **The system prompt cannot change inside a session.** The CLI records it on the first turn (`--system-prompt-snapshot`), so the glossary entries travel in each user message. This costs a few tokens per section and `ClaudeCliSessionChatModel` starts a new session when the system prompt differs.

### Reporting

- The usage of the session is added to the report of each file, but not to the batch total of `TcmTranslationService.runAll`, which only sums the `StepChats` usage.
- In `report.md` the `translate` step shows "LLM: 0 calls" for the session engine, because its calls are metered outside `StepChats`. Only the "LLM usage" list has the real numbers.

### Code

- `TcmTranslationService.run` is split in two overloads to close the session. The setup and run blocks inside would be easier to read if they were extracted into smaller methods.

### Tests

- No automated test runs the session engine through `TcmTranslationService`: skipping `refine-translation`, one session per file in a batch, the cache key that tells `llm` and the session engine apart, and closing the session after a failed run.
- No automated test uses the real `claude` binary. The end-to-end check was done by hand with a 4-section file and the `haiku` model.
