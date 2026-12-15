# tool-tcm-book-trans-workflow

A workflow (not a core library): it chains several tool cores into a multi-step process for Traditional Chinese Medicine textbooks. The `MEDDOC_*` environment variables keep the prefix of the former module name.

Translates Traditional Chinese Medicine documents, such as textbooks scanned from print and OCR'd, from Chinese into a target language (Vietnamese by default). It writes a DOCX and a report that lists what was fixed, what was skipped and what still looks suspicious.

Every LLM step (`text-correct`, `translate`, `polish-target`, `format-target`) gets its own chat backend, an `LlmClient` (`java-ai`) or the Claude Code CLI (see [Choosing the LLM per step](#choosing-the-llm-per-step)); DOCX ↔ Markdown conversion comes from `java-document`. The module only uses `tool-doc-trans-core` for `LanguageCode`: the translation is not done by its `TextTranslator`, and results are cached per LLM answer and per step (see [Cache](#cache)).

## Workflow

```
source (.docx/.md/.markdown/.txt)
   │  load (always)                                ──► 01_load.md
   ▼
   │  text-correct:     OCR cleanup                ──► 02_text_correct.md
   ▼
   │  scan-source:      suspicious text (always)   ──► (report only)
   ▼
   │  structure-source: structure the Chinese text ──► 04_structure_source.md
   ▼
   │  glossary:         prepared term table        ──► 05_glossary.md
   ▼
   │  translate:        LLM, one section per call  ──► 06_translate.md
   ▼
   │  polish-target:    friendlier style (VI)      ──► 07_polish_target.md
   ▼
   │  format-target:    Vietnamese format (VI)     ──► 08_format_target.md
   ▼
   │  scan-target:      suspicious text (always)   ──► (report only)
   ▼
   │  check-doses:      doses vs. the source       ──► 10_check_doses.md
   ▼
   │  export:           DOCX                       ──► 11_<name>_<language>.docx
```

`service.TcmBookTranslationService.run` runs the selected steps in order. Every run writes into its own folder, and every step writes a new numbered file, so a step never overwrites the result of an earlier one (see [Output files](#output-files)). `report.md` is always written.

### Choosing the steps

`load`, `scan-source`, `glossary` and `scan-target` always run and cannot be selected (a scan is skipped when it does not apply to the run, and `glossary` is skipped when there is no `translate`, the target is `ZH`, or no glossary source exists). The other seven steps are selectable, and all of them run by default:

| Step | What it does |
| --- | --- |
| `text-correct` | OCR cleanup with the LLM, then a scan for suspicious text |
| `structure-source` | Structures the Chinese text into headings |
| `translate` | Translates with the LLM |
| `polish-target` | Edits the Vietnamese translation into a friendlier style with the LLM (target `VI` only) |
| `format-target` | Reformats the Vietnamese translation (target `VI` only) |
| `check-doses` | Compares the doses and quantities of the translation with the source, section by section, without an LLM (needs `translate` in the same run, not for target `ZH`) |
| `export` | Converts the last Markdown file to DOCX |

A step that is not selected is skipped: it writes no file, and its number is left as a gap. Each step works on the output of the last step that ran, or on the loaded input when none ran. So you can start in the middle, for example give an already translated `.md` and run only `format-target,export`.

Two things to know when steps are left out:

- The Vietnamese section labels and the deterministic formatting (`## Đại cương`, heading case, normalization) are applied by `translate` itself, by matching the translated headings to the Chinese headings of `structure-source` in the same run. Without `structure-source` the translation is left raw. `format-target` only runs the LLM section formatting.
- Without `export`, the report says so and points to the last Markdown file written.

### Quality gates

After the load and after every selected step, `core.quality.QualityGateUtils` checks the output of that stage against the thresholds of `core.quality.GatePolicy`. When a gate fails, the run stops before the next stage: the files written so far stay in the run folder, `report.md` is written with every gate result, and a `QualityGateException` is thrown.

| Stage | Fails when | Default |
| --- | --- | --- |
| load | no text, or no Chinese text while `text-correct`, `structure-source` or `translate` will run | at least 1 Han character |
| `text-correct` | text blocks are lost, or the share of Han characters kept drops (the LLM translated or cut the text) | kept ≥ 0.95 |
| `structure-source` | no heading of level 1-3, or too many Han characters are lost | kept ≥ 0.80 (removed `文献摘要` and `病案` sections are not counted as lost) |
| `translate` | failed sections, block count outside the range, too many blocks still in Chinese (target other than `ZH`), or changed heading levels when `structure-source` and `format-target` (VI) both run | 0 failed, ratio 0.8-1.25, ≤ 5% in Chinese |
| `polish-target` | failed sections, block count outside the range, a changed number or level of headings, Chinese coming back | 0 failed, ratio 0.8-1.25 |
| `format-target` | fewer headings of level 1-3, failed LLM calls, too many blocks still in Chinese | 0 failed calls |
| `check-doses` | a section has doses that differ from the source (a missing, added or changed number next to a dose unit) | 0 sections |
| `export` | the DOCX is missing, empty or has no text when read back | none |

A refine step that matches nothing is still only a warning in the report. Pass a custom policy through the Java API: `new TcmBookTranslationService(llmClient, new GatePolicy(...))`. From the command line a failed gate prints the report, then the reason, and exits with code 1.

### Load the input

`SourceMarkdownUtils.toMarkdown` (java-document) reads `.docx` (through the DOCX → Markdown converter) and `.md`, `.markdown` or `.txt` (read as Markdown). Any other extension fails the run (the report is still written).

### text-correct

Not run when the translation uses the [Claude skill engine](#claude-skill-engine).

This step was called `fix-ocr`. The old name still works in `--steps` and `--llm`, and `DOCTRANS_LLM_FIX_OCR` is used when `DOCTRANS_LLM_TEXT_CORRECT` is not set. The dev-desk parameters are `step-text-correct` and `llm-text-correct`.

`core.ocr.OcrCleanup.clean`:

1. Normalizes the text with `TcmMarkdownRefiners.forSource()`.
2. Turns ordered lists into plain paragraphs, keeping the numbers as `1、...`. A paragraph that starts with `1.` would be parsed back as a list; `1、` stays a paragraph, so the translation sees it as normal text. After the translation the numbers are restored to `1. ...`.
3. Sends every non-empty heading and paragraph to the LLM through `MarkdownTextCorrector` (`tool-text-correction-core`) with the `ZH_OCR` prompt `prompts/ocr-correct-chinese.md`, up to 5 blocks at a time.
4. Keeps the corrected blocks and records each changed block as a `CorrectionFix` (block index, before, after).

Then `core.check.SuspiciousTextUtils.scanSource` flags stray characters left after cleanup, paragraphs that look cut off, and herb composition lines with suspicious doses.

### structure-source

`core.format.TcmFormatPipelines.structureSource` works on the Chinese document, whose layout is stable and does not depend on the translation:

- merges `第N章` and the next paragraph into the chapter title (`#`), only when that paragraph looks like a name (short, no punctuation or leading number);
- removes the learning objectives under the chapter title: a run of short paragraphs numbered 1, 2, 3, ... Anything else (for example `3.5g ...`) is kept;
- turns `第N节 ...` paragraphs into `##` headings;
- turns the paragraph before `【组成】` into a `###` formula heading;
- turns every `【...】` paragraph into a `####` heading plus its content;
- removes the `#### 文献摘要` and `#### 病案` sections (up to the next heading of level 4 or higher). Their Han characters are left out of the retention base of the `structure-source` gate and shown as `removed Han` in its metrics.

Each step is wrapped by `safe(...)`: if a step throws, it is skipped, the document is left unchanged, and the step and the reason are listed in the report. The structure steps are also reported when they match nothing, so a layout the pipeline does not recognise is not silent.

### glossary

`core.glossary.GlossarySource` loads a prepared `Glossary` before `translate` (not for target `ZH`, only when `translate` is selected). It always runs and cannot be selected. There is no LLM call. The implementations are `ClasspathGlossarySource` (the built-in `glossary/glossary.csv`), `FileGlossarySource` (`--glossary <file>`) and `CompositeGlossarySource` (merges several sources, the later one wins per term). A database or vector-search source can implement the same interface later.

For target `VI` the built-in `src/main/resources/glossary/glossary.csv` is always loaded; a `--glossary` file is merged on top of it, and when a term appears in both, the rows of the user file replace every built-in row of that term. For other targets only the `--glossary` file is used, and without one the step is skipped. The prompts under `prompts/` only hold general rules: the terms (formula, herb and book names, fixed section labels, ancient units, the "bài thuốc" rule) live in the glossary, and the Vietnamese style rules in `prompts/translate-tcm-text.vi.md`, which is added to the translate prompt for target `VI`.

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

`translate` then adds to its system prompt, for each section, only the entries whose source term appears in that section (the longest term wins, so `生石膏` does not also match `石膏`). When a term has several rows, all of them are listed with their context and the LLM picks the one that fits. `05_glossary.md` lists the entries found in the document for review.

### translate

This section describes the default `llm` engine; see [Claude skill engine](#claude-skill-engine) for the other one.

`core.translate.LlmMarkdownTranslator` splits the document into sections and sends each section to `LlmClient.chat` as one long Markdown text:

- a section starts at every heading of level 1 to 3 (for example one formula = `###` with its `####` parts). A `###` formula section is sent whole (up to 15000 characters, then split at its `####` sub-headings); any other section longer than 4000 characters is split again between blocks;
- up to 5 sections are translated at the same time, and the results are put back in order;
- the system prompt is `prompts/translate-tcm-text.md`, with the target language filled in. It asks the model to keep the Markdown structure, the numbering and the dose units;
- if a call fails or answers nothing, that section is kept in the original language, and the report counts it and shows the first error. If the answer changes the heading levels, the section is kept but the report gets a warning, because the section labels of `format-target` rely on the same headings;
- list numbers are normalised to plain `1. text` paragraphs.

### polish-target

`core.translate.LlmMarkdownPolisher` runs on the translated document (target `VI` only). It reuses the section chunking, the concurrency and the "keep the section on failure" rule of `translate`, with the system prompt `prompts/polish-vietnamese.md`: rewrite stiff, word-by-word sentences into natural modern Vietnamese for students and practitioners, keeping the facts, the Hán-Việt terms, the doses and the Markdown structure. The step must not change the headings, because `format-target` sets the section labels from the Chinese headings by position; a changed heading level fails the gate. Sections whose call fails are kept as translated and listed in the report.

### format-target

`core.format.TcmFormatPipelines.formatTarget` runs on the translated document (target `VI` only). It is a `core.markdown.MarkdownPipeline` of `core.markdown.MarkdownAction` steps that:

- set the section labels from a fixed dictionary, matching the k-th `####` heading of the translation to the k-th `####` heading of the Chinese source (`relabelHeadings`). If the number of `####` headings, overall or per section, differs, the step is skipped and the reason is reported;
- add `## Đại cương`, turn ordered lists into paragraphs and upper-case the formula names;
- use the LLM to turn `Thành phần` into a table, normalize `Phụ phương`, and rewrite `Cách dùng` as modern usage instructions. When one call fails, that formula is kept unchanged and the next one goes on; the failure is reported with the formula name;
- normalize the text with `TcmMarkdownRefiners.defaultMedical()`.

| Source label | Vietnamese label |
| --- | --- |
| 组成 | Thành phần |
| 用法 | Cách dùng |
| 功用 | Công dụng |
| 主治 | Chủ trị |
| 方解 | Giải nghĩa bài thuốc |
| 运用 | Vận dụng lâm sàng |
| 附方 | Phụ phương |

After `translate` and `format-target`, `core.check.SuspiciousTextUtils.scanTranslation` flags Chinese text that is still in the output. It is skipped when the target is `ZH`.

### check-doses

`core.check.DoseCheckUtils` compares the translation with the Chinese text that `translate` received, without an LLM. It reads every number that sits next to a dose unit (`克`, `g`, `钱`, `两`, `分`, `枚`, `片`, `斤`, `ml` and their Vietnamese forms such as `chỉ`, `lạng`, `cân`; Chinese numerals and `半` / `nửa` are understood, and ranges give two numbers). The documents are split at the `###` headings and compared section by section as a multiset of numbers; when the two documents do not have the same number of `###` sections, the whole document is compared at once. The units are not converted, so a translation must keep the numbers of the source.

The step is skipped when `translate` did not run in the same run, or the target is `ZH`. It writes `10_check_doses.md` with the sections that differ, and the gate fails above `GatePolicy.maxDoseMismatches` (default 0).

### export

`MarkdownDocxConverterUtils` converts the last Markdown file of the run to DOCX.

## Output files

Each run creates its own folder `<out>/<yyyyMMdd_HHmmss>/` (a suffix `_1`, `_2`, ... is added if the name is already taken). Every step writes a new file, so you can open any step and compare it with the next one. `<name>` is the source file name without its extension.

| File | Written by | Content |
| --- | --- | --- |
| `01_load.md` | load | Source converted to Markdown |
| `02_text_correct.md` | `text-correct` | Source after OCR cleanup, still in Chinese |
| `04_structure_source.md` | `structure-source` | Chinese source after the structure refine. This is the file that gets translated |
| `05_glossary.md` | `glossary` | Glossary of the names used for the translation (not the document: later steps ignore it) |
| `06_translate.md` | `translate` | Translation |
| `07_polish_target.md` | `polish-target` | Translation after the style edit |
| `08_format_target.md` | `format-target` | Translation after the Vietnamese refine |
| `10_check_doses.md` | `check-doses` | Table of the sections whose doses differ (not the document) |
| `11_<name>_<suffix>.docx` | `export` | Final DOCX. Suffix: `tieng_Viet` (VI), `tieng_Anh` (EN), `tieng_Nhat` (JA), `tieng_Trung` (ZH) |
| `report.md` | always | Report: steps, quality gate results, a `## Steps` section with one entry per step (status, output file, block counts, time, gate, details and LLM usage), run folder, target language, sections translated and failed, OCR fixes, skipped refine steps, translation warnings and suspicious text (for the target `VI`, this includes any remaining `tễ`, which should read `bài thuốc`). Each suspect names the file its block number refers to. When the run fails, the report is still written with `Output: none` and the error |

The numbers are fixed per step, so a step that did not run leaves a gap.

## Packages

Root package: `tungnn.tutor.java.tool.tcmbooktrans`. The code is split into layers, and a layer only imports the layers below it (checked by `LayerDependencyTest`):

| Layer | May import |
| --- | --- |
| `source` | nothing |
| `core` | `source` |
| `llm` | `core`, `source` |
| `service` | `llm`, `core`, `source` |
| root (`TcmBookTransApp`) | everything |

| Package | Purpose |
| --- | --- |
| `tcmbooktrans` | `TcmBookTransApp`, the command-line entry point |
| `service` | The public API: `TcmBookTranslationService` (the workflow), `TcmBookTranslationRequest` |
| `service.report` | `TcmBookReport`, `StepReport`, `StepStatus`: the content of `report.md` |
| `llm` | Per-step LLM wiring: `ChatSpecUtils` (spec resolution), `StepChats`. Chats are java-ai `ConfiguredChat`s. Clients, `LlmSpec`, usage metering and the `claude-cli` provider live in java-ai |
| `core` | The domain: `Step`, and the packages below |
| `core.step` | One `StepRunner` per step (`load`, `text-correct`, `scan-source`, `structure-source`, `glossary`, `translate`, `polish-target`, `format-target`, `scan-target`, `check-doses`, `export`) and the shared `PipelineState` |
| `core.glossary` | `GlossarySource`, `FileGlossarySource` (`Glossary` and `GlossaryEntry` live in `tool-doc-trans-core`): the prepared term table used by `translate` |
| `core.ocr` | `OcrCleanup`: medical normalization, then LLM OCR correction from `tool-text-correction-core` |
| `core.check` | `SuspiciousTextUtils`, `Suspect`, `DoseCheckUtils`, `DoseMismatch`: detect text and doses that need a manual check |
| `core.translate` | The `TcmBookTranslator`s (each a `DocumentTranslator`): `LlmMarkdownTranslator` (through `TextChat`, section by section) and `ClaudeSkillTranslator` |
| `core.markdown` | `TcmMarkdownActions`, `TcmMarkdownRefiners`: medical/Vietnamese/Chinese Markdown rules. Generic `MarkdownAction`, `MarkdownPipeline`, `MarkdownRefiner`, `MarkdownTransformUtils` live in java-document |
| `core.quality` | `GatePolicy`, `GateResult`, `QualityGateUtils`, `QualityGateException`: the quality gate of each stage |
| `core.format` | `TcmFormatPipelines`: the structure recipe for the Chinese text and the refine recipe for Vietnamese |

## Prompts

Stored in `src/main/resources/prompts/`.

| File | Used by |
| --- | --- |
| `ocr-correct-chinese.md` | `OcrCleanup` (`text-correct`) |
| `translate-tcm-text.md` | `LlmMarkdownTranslator` (`translate`) |
| `polish-vietnamese.md` | System prompt of the `polish-target` step |
| `format-ingredients-table.md` | `Thành phần` section of `TcmFormatPipelines` (`format-target`) |
| `format-variant-formulas.md` | `Phụ phương` section of `TcmFormatPipelines` (`format-target`) |
| `format-usage-instructions.md` | `Cách dùng` section of `TcmFormatPipelines` (`format-target`) |

## Usage

### Run the tool

You need Java 25, Maven, and an API key for the LLM provider in an env file.

**1. Configure the provider.** `dev.env` at the repo root (copy `.env.example` if you do not have it yet) must contain the key of the provider you use. The app uses `deepseek` unless `DOCTRANS_TRANSLATOR_PROVIDER` says otherwise:

```
DOCTRANS_TRANSLATOR_PROVIDER=deepseek
DEEPSEEK_API_KEY=...
```

**2. Build once** (and again after you change another module), from the repo root. This installs the modules that this one depends on:

```
mvn -DskipTests install -pl modules/java-tool/tool-tcm-book-trans-workflow -am
```

**3. Run** from the repo root. Load the env file into the shell first, then start the app with `exec:exec` (the app's `main` is not public, so `exec:java` cannot start it):

```
set -a; source dev.env; set +a

mvn -q -pl modules/java-tool/tool-tcm-book-trans-workflow compile exec:exec \
  -Dexec.executable=java -Dexec.workingdir="$PWD" \
  -Dexec.args="-cp %classpath tungnn.tutor.java.tool.tcmbooktrans.TcmBookTransApp \"storage/book/Chương 3.docx\" --lang VI --out storage/book/out"
```

**Or run the jar.** Build the self-contained jar, from the repo root:

```
mvn -DskipTests package -pl modules/java-tool/tool-tcm-book-trans-workflow -am
```

This writes `modules/java-tool/tool-tcm-book-trans-workflow/target/tool-tcm-book-trans-workflow-0.0.1-SNAPSHOT-all.jar`. Run it from the repo root, after loading the env file:

```
set -a; source dev.env; set +a

java -jar modules/java-tool/tool-tcm-book-trans-workflow/target/tool-tcm-book-trans-workflow-0.0.1-SNAPSHOT-all.jar \
  "storage/book/Chương 3.docx" --lang VI --out storage/book/out
```

The arguments are the same as in "Command line" below, written as normal shell arguments (no `-Dexec.args`). Relative paths resolve from the current folder. The jar can be copied anywhere; it only needs Java 25 and the env variables.

Notes:

- Everything after `TcmBookTransApp` inside `-Dexec.args` is the application's own arguments (see the table below). Put a path with spaces in `\"...\"` as above.
- `-Dexec.workingdir="$PWD"` makes relative paths (the input and `--out`) resolve from the repo root; without it they resolve from the module folder.
- The result is in `<out>/<yyyyMMdd_HHmmss>/`; the report is also printed to the console. Without `--out`, the run folder goes next to the input file.
- A real run makes billed LLM calls. To check the setup without any call, run only the `export` step: `--steps export`.
- Alternatively, run `TcmBookTransApp` from the IDE with the same program arguments, and set the env variables of `dev.env` in the run configuration.
- The same workflow is available in the dev-desk app as the "TCM Book Translator" tool (plugin `plugin-tcm-book-trans`); see "Run dev-desk" in the root `README.md`.

### Command line

Arguments of `TcmBookTransApp`:

```
TcmBookTransApp <input.docx|md|txt>... [--lang VI] [--out dir] [--steps text-correct,structure-source,translate,polish-target,format-target,check-doses,export] [--no-refine] [--glossary file.csv|tsv|md]
```

| Option | Default | Meaning |
| --- | --- | --- |
| `--lang` | `VI` | Target language code (`VI`, `EN`, `JA`, `ZH`, ...) |
| `--out` | folder of the first input file | Directory that holds the run folders |
| `--steps` | all steps | Comma separated steps to run |
| `--no-refine` | refine on | Removes `structure-source`, `polish-target` and `format-target` from the steps |

Several inputs can be given before the first option. They run one after another into `<out>/batch_<timestamp>/NN-<name>/<timestamp>/`, with a `batch-report.md` in the batch folder. A failed file does not stop the others, and the exit code is 1 when any file failed. A step selection that cannot run is rejected before the batch starts. Running out of memory stops the batch, and `batch-report.md` then lists the files that did not run.

Argument examples (put them after `TcmBookTransApp` in `-Dexec.args`, or after the jar path):

```
# everything
"Chương 3.docx"

# only clean the OCR and look at 02_text_correct.md
"Chương 3.docx" --steps text-correct

# translate an already cleaned file, no DOCX
02_text_correct.md --steps structure-source,translate,format-target

# two chapters in one batch
"Chương 3.docx" "Chương 4.docx"

# translate to English, without the refine steps
"Chương 3.docx" --lang EN --no-refine
```

A missing option value, an unknown language code or an unknown step prints the reason and the usage, and exits with code 1. A failed quality gate also exits with code 1 (after printing the report) (with `exec:exec`, Maven then reports "Command execution failed", which is expected).

### Java API

```java
var service = new TcmBookTranslationService(llmClient);
var report = service.run(new TcmBookTranslationRequest(
        Path.of("book.docx"), LanguageCode.VI, Path.of("out"), Step.all()));
System.out.println(report.render());
```

`TcmBookTranslationRequest` takes the set of steps (`null` means all of them). The report's `runDir()` is the folder of this run, `outputDocx()` is `null` when `export` did not run, and `finalFile()` is the last file written. The same service is used by the `TcmBookTranslateTool` in `plugin-tcm-book-trans` (dev-desk): it has one boolean `step-<name>` parameter per selectable step (for example `step-translate=false`), and it writes the run folders under `<dataDir>/runs/` and keeps them. When `export` is not selected it returns the last Markdown file instead of a DOCX.

`service.runAll(sources, template)` runs one request per source, taking every other setting from the template, and returns a `TcmBookBatchReport`. In dev-desk, uploading more than one file uses it and returns a single zip.

## Configuration

The app reads the provider from the environment:

| Variable | Purpose |
| --- | --- |
| `DOCTRANS_TRANSLATOR_PROVIDER` | LLM provider name. Defaults to `deepseek` when unset |
| Provider key, e.g. `DEEPSEEK_API_KEY` | API key for the chosen provider |

See `.env.example` at the repo root for the provider options.

## Extending the refine pipeline

Add a step in `TcmFormatPipelines.vietnamese`:

```java
.step("Describe the step", safe(skipped, "short name", MarkdownTransformUtils.renameHeading(4, "Old", "New")))
```

For an LLM-based step, use `TcmMarkdownActions.llmSection(headingText, level, llmClient, prompt, onError)` with a new prompt file in `prompts/`.

## Claude skill engine

`--translate-engine claude-skill` (dev-desk: **Translate engine** = `CLAUDE_SKILL`, Java: `request.withTranslateEngine(TranslateEngine.CLAUDE_SKILL)`) replaces the chunked LLM translation: the Claude Code CLI runs the skill `/dich-giao-trinh-markdown` once on the whole document. The default engine is `llm`, or the value of `MEDDOC_TRANSLATE_ENGINE` when set (the flag and the dev-desk field override it).

- `text-correct`, `polish-target` and `glossary` are always skipped (`--glossary` is ignored, the skill gets no glossary). `text-correct` and `polish-target` are skipped because the skill repairs the OCR errors and its translation needs no polishing. `report.md` lists both as skipped. The other selected steps run as usual, and `format-target` and `check-doses` still use the LLM chosen for them.
- The step writes `source.md` and the translation into `<run folder>/claude-skill/`, and the short report of the skill into `claude_skill_report.md`.
- The cost and tokens are shown in the `LLM usage` section of `report.md`, but are not part of the totals, including the batch total.
- The result is cached like every step. The cache does not notice a change of the installed skill; use `--cache refresh` after editing it.
- The skill merges lines broken by OCR, so the block ratio of the `translate` quality gate (0.8-1.25) can fail on very broken sources.

Requirements: the `claude` CLI is logged in and the skill is installed in the user settings (`~/.claude/skills`). The run is unattended and lets Claude read files, write inside its work folder and run `python3`, so only translate documents you trust. Your user settings apply to the run as well (allow rules, hooks, `~/.claude/CLAUDE.md`). Denied tool calls are reported in the step details of `report.md`.

| Variable | Default | Meaning |
| --- | --- | --- |
| `MEDDOC_CLAUDE_SKILL` | `dich-giao-trinh-markdown` | Skill name, for example a namespaced one |
| `MEDDOC_CLAUDE_SKILL_FILE` | unset | Path of a `SKILL.md` passed as system prompt instead of calling the skill by name |
| `MEDDOC_TRANSLATE_ENGINE` | `llm` | Default engine: `llm` or `claude-skill`; `--translate-engine` and the dev-desk **Translate engine** field win |
| `MEDDOC_CLAUDE_SKILL_TIMEOUT_SECONDS` | `3600` | Time limit for one document |
| `MEDDOC_CLAUDE_SKILL_MAX_TURNS` | none | `--max-turns` of the skill run; `CLAUDE_CLI_MAX_TURNS` does not apply to it |
| `MEDDOC_CLAUDE_SKILL_MODEL`, `MEDDOC_CLAUDE_SKILL_EFFORT` | unset | Model and effort of the skill; unset = `CLAUDE_CLI_MODEL` / `CLAUDE_CLI_EFFORT`. The dev-desk **Claude skill model** field (`model[@effort]`, e.g. `opus@high`) wins |
| `CLAUDE_CLI_PATH`, `CLAUDE_CLI_MODEL`, `CLAUDE_CLI_EFFORT` | `claude`, `sonnet`, `medium` | CLI used for the run and fallback model/effort; `--llm translate=...` does not apply |

The `llm` and `claude-skill` settings can all stay in the environment at once; only the chosen engine is used. In dev-desk the `DOCTRANS_LLM_*` variables do not apply, the form fields do.

## Choosing the LLM per step

Each LLM step has its own client, and you choose the backend and the model of each one. The spec is `<backend>[:<model>]`, plus an optional `@<effort>` (`low`, `medium`, `high`, `xhigh` or `max`) for `claude-cli` only, where the backend is `claude-cli` (the `claude -p` command line, which uses a Claude Code login and no API key) or a `java-ai` provider such as `deepseek`, `anthropic`, `openai` or `ollama`. The model is everything after the first `:`, so `ollama:qwen3:8b` is the model `qwen3:8b`. Without a model, the default of the backend is used. The `@<effort>` suffix wins over `CLAUDE_CLI_EFFORT`, so `claude-cli:sonnet@low` and `claude-cli@low` set the effort of one step.

```
java -jar tool-tcm-book-trans-workflow-*-all.jar book.docx \
    --llm default=deepseek --llm translate=claude-cli:sonnet@medium --llm polish-target=gemini
DOCTRANS_LLM_TRANSLATE=claude-cli:sonnet java -jar ... book.md --steps translate,export
```

Per step, the first value found wins: `--llm <step>=<spec>`, then `DOCTRANS_LLM_<STEP>` (`TEXT_CORRECT`, `TRANSLATE`, `POLISH_TARGET`, `FORMAT_TARGET`), then the default. The default is `--llm default=<spec>`, then `DOCTRANS_LLM_DEFAULT`, then `DOCTRANS_TRANSLATOR_PROVIDER`, then `deepseek`. `structure-source`, `glossary`, `check-doses` and `export` do not use an LLM and cannot be configured.

The dev-desk tool differs: each step uses its `llm-<step>` field, else the provider chosen on the form. `DOCTRANS_LLM_DEFAULT` and `DOCTRANS_LLM_<STEP>` do not override the form. API keys, base URLs and model names still come from the environment or `llm.properties`.

When the `translate` step uses Claude (`claude-cli` or the `anthropic` provider), the `polish-target` step is always skipped, even when it is selected with `--steps` or configured with `--llm polish-target=...`. This rule has priority over every other setting, applies whatever the steps of the run are, and is written in the skipped list of `report.md`. Running only `--steps polish-target` in that case fails because nothing is left to run.

A client is created only when its step runs, so a missing API key only matters for the steps that need it. With `--steps translate,export --llm translate=claude-cli`, no API key is needed at all.

Claude CLI calls run in an empty working directory with no tools, MCP servers, slash commands or user settings, so `CLAUDE.md` files and hooks do not reach the prompt. Every section is one call: the prompt is the system prompt, the Markdown section goes through stdin, and the reply is read from the JSON output.

| Variable | Default | Purpose |
| --- | --- | --- |
| `CLAUDE_CLI_PATH` | `claude` | Path of the executable, needed when it is not on the `PATH` (IDE launches on macOS) |
| `CLAUDE_CLI_MODEL` | `sonnet` | Model when the spec has none |
| `CLAUDE_CLI_EFFORT` | `medium` | `low`, `medium`, `high`, `xhigh` or `max` |
| `CLAUDE_CLI_TIMEOUT_SECONDS` | `600` | Timeout of one call, the process is killed after it |
| `CLAUDE_CLI_MAX_TURNS` | none | `--max-turns` of one call |
| `DOCTRANS_CLAUDE_CLI_CONCURRENCY` | `2` | Parallel Claude CLI calls; keep it low for subscription rate limits |

Each run lists the calls and tokens (input, cache, output, thinking) of every step that uses an LLM, with any backend, in its entry of the `## Steps` section and in the `## LLM usage` section of `report.md` (with a total), and in the log. The cost is only known for `claude-cli`; other backends show `$n/a`, and a provider that returns no usage data shows `tokens not reported by provider`. `in` always includes the cached tokens, `cache` is the part of it that was read from the cache. A call that fails after the model ran (for example a `claude-cli` answer cut at `max_tokens`) is counted as failed with its tokens and cost; a call that throws before any answer, or a backend API error, has no usage data. A step that fails still shows the usage of its calls. A real section measured on `sonnet` with `medium` effort costs about a third of `opus` with `high` effort and uses no thinking tokens.

A failed call (usage limit, timeout, refusal, truncation at `max_tokens`) is a failed section: the original text is kept and the quality gate of that step stops the run.

## Cache

A run reuses the work of earlier runs at two levels, both under `<outputDir>/.cache` (the dev-desk plugin uses `<dataDir>/cache`):

- `llm/<step>/`: one file per LLM answer, keyed by the model, the system prompt and the text sent. A run that failed halfway only asks for the missing answers.
- `steps/<step>/`: the output of `text-correct`, `translate`, `polish-target` and `format-target`, keyed by the input document, the model, the prompts, the glossary and the gate policy. It is stored only when the gate passed and no section failed.

Choose the mode with `--cache on|off|refresh` (default `on`). `refresh` asks the LLM again and stores the new answers; use it when a cached answer is wrong, for example after a quality gate failed on LLM output. Steps whose model cannot be identified (a custom `StepChats` without labels) are not cached.

If a code change alters the output of a cached step without changing its prompt, bump `VERSION` in `service.StepCaching`.

## Technical debt

Known gaps and shortcuts, to be handled later. They are grouped by area, with the reason each one matters.

### Claude session engine (`claude-session`)

The engine translates section by section, one after another, in a single Claude CLI session per document (`ClaudeCliUtils.converse`, `ClaudeCliSession`, `ClaudeCliSessionChat` (java-ai), `LlmMarkdownTranslator.session`). `TcmBookTranslators` (package `service`) owns the choice of engine: the steps an engine drops, the translate step runner, the session lifecycle, the section counters and the usage line. Each translator builds its own step cache key (`cacheKey`); polishing is `LlmMarkdownPolisher`. `CLAUDE_CLI_MAX_TURNS` applies to this engine too: it limits each section call (not the whole session), and a section that hits it is kept untranslated while the session restarts.

- **Context limit is unverified.** It is not known whether `claude -p` compacts the context itself when a long document fills it, or fails. Only a 4-section file was tried. Today a failed turn restarts the session, so the remaining sections lose the earlier context, and the failed section is kept as the original. Try a large document, then decide between compacting, splitting the document or rotating the session at a size limit.
- **A restart drops all context.** After a failure the new session starts empty, so terms chosen earlier can drift. Consider re-sending a short summary or the terms already used.
- **Strictly sequential.** Sections cannot run in parallel inside one session, so a large document is much slower than the `llm` engine (concurrency 2 to 5). Splitting a document across several sessions is the only way to get parallelism back.
- **No per-section cache.** The session engine bypasses `CachingTextChat`, because a cache hit would skip a turn and leave the session without that section. A run that failed halfway translates everything again; only the step-level cache applies.
- **The cost depends on CLI behavior.** `total_cost_usd` is the total of the session so far, so `ClaudeCliSessionChat` reports the difference between turns. If the CLI changes this, the cost in the report becomes wrong.
- **Session files are removed by scanning `~/.claude/projects/*`** for `<session id>.jsonl` (`ClaudeCliSession.close`). If the CLI changes where it stores sessions, files are left behind silently. A crash before `close` also leaves them.
- **The system prompt cannot change inside a session.** The CLI records it on the first turn (`--system-prompt-snapshot`), so the glossary entries travel in each user message. This costs a few tokens per section and `ClaudeCliSessionChat` starts a new session when the system prompt differs.

### Reporting

- The usage of the session is added to the report of each file, but not to the batch total of `TcmBookTranslationService.runAll`, which only sums the `StepChats` usage.
- In `report.md` the `translate` step shows "LLM: 0 calls" for the session engine, because its calls are metered outside `StepChats`. Only the "LLM usage" list has the real numbers.

### Code

- The dev-desk form field `claudeSkillModel` is reused for `CLAUDE_SESSION`. Rename it to a neutral name such as `claudeModel` (the saved forms and the tests use the old key, so it needs a migration or an alias).
- `TcmBookTranslationService.run` is split in two overloads to close the session. The setup and run blocks inside would be easier to read if they were extracted into smaller methods.

### Tests

- No automated test runs the session engine through `TcmBookTranslationService`: skipping `polish-target`, one session per file in a batch, the cache key that tells `llm` and `claude-session` apart, and closing the session after a failed run.
- No automated test uses the real `claude` binary. The end-to-end check was done by hand with a 4-section file and the `haiku` model.
