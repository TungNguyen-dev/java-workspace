# Plan: TCM translator chạy theo definition `steps:` (def.yaml)

> Trạng thái: Draft · Cập nhật: 2026-12-28 · Module: `modules/tool/tool-core/tool-doc-trans-tcm-core`, `modules/tool/tool-dev-desk/tool-dev-desk-plugins/plugin-tcm-book-trans`, `modules/java/java-infra/java-component/java-document`

> **TODO:** chưa bắt đầu thực hiện; bắt đầu từ Phase 1 và Phase 2.

## Context

Mục tiêu: một tool dịch tài liệu theo từng step. Mọi thông tin của một lần dịch nằm trong một file def.yaml: ngôn ngữ nguồn và đích, glossary, LLM, danh sách step kèm `actions` và `verify`, thiết kế DOCX. Java chỉ cung cấp engine. Giao diện dev-desk chỉ còn file, def (chọn từ danh sách) và cache.

Đã chốt:

- `revise-translation` chỉ đổi văn phong và thuật ngữ (giữ ý, số liệu, liều, heading, không thêm nội dung); mặc định bật; LLM riêng; không tự skip khi dịch bằng Claude; không web search. Trong schema mới, đây là step `revise`, tắt bằng `enabled: false`.
- Coi là triển khai mới: không giữ cache cũ, không tương thích ngược với tên step, flag, env, tham số dev-desk hay tên file output.
- Không có LLM mặc định: mỗi step dùng LLM tự khai báo `llm` của nó trong def. Không có `llm` cấp file, không lấy `DEV_DESK_DEFAULT_*`.
- Mỗi def dùng cho một ngôn ngữ đích. Nhãn section cố định được điền trước khi dịch.
- Map section 1:1 theo thứ tự của sách gốc, không có action sắp xếp lại (`reorder-sections`).

## Hướng làm

### Schema

```yaml
name: <kebab-case>            # bắt buộc
source-language: ZH           # tuỳ chọn; có thì bật check has-han của read-source
target-language: VI           # bắt buộc, LanguageCode
glossary: [<path>...]         # classpath: hoặc tương đối với thư mục def; nguồn sau thắng
cache: on                     # on | off | refresh
steps:                        # chạy đúng thứ tự
  - id: <kebab-case, duy nhất>    # tên file output NN_<id>.md, namespace cache
    engine: <engine trong catalogue>
    enabled: true
    llm: {provider, model, effort, temperature, concurrency}   # bắt buộc nếu step gọi LLM
    <tham số của engine>          # actions, prompt, sections, ...
    on-failure: stop              # stop | keep-previous | warn, mặc định cho các check
    verify: [{check: <tên>, <tham số>, on-failure: ...}]
```

Không có điều kiện, biến, biểu thức hay vòng lặp. `engine`, `action`, `check` đều thuộc tập đóng cài trong Java; `StepId` bị bỏ. Đọc bằng `jackson-dataformat-yaml` (Jackson 3, theo BOM), fail on unknown và duplicate key.

### Engine

| engine | Code có sẵn | Tham số |
| --- | --- | --- |
| `ocr-correct` | `OcrCleaner`, `CorrectTextStep` | `llm` |
| `scan` | `SuspiciousTextUtils.scanSource` / `scanTranslation` (theo vị trí so với `translate`) | |
| `markdown-actions` | `RecipeUtils` (mới) gọi `MarkdownActionUtils` / `MarkdownTransformUtils` | `actions`, `sections`, `llm` |
| `load-glossary` | các `GlossarySource` | dùng `glossary` chung |
| `translate` | `mode: sections`/`session` → `LlmMarkdownTranslator`; `skill` → `ClaudeSkillTranslator` | `prompt`, `language-rules`, `split`, `skill`, `timeout-seconds`, `max-turns` |
| `revise` | `LlmMarkdownReviser` | `prompt` |
| `dose-check` | `DoseCheckUtils`, không bao giờ fail | `section-level` |
| `export-docx` | `MarkdownDocxConverterUtils` | `file-suffix`, `template`, `style` |

Action: `strip-bold`, `chapter-title`, `remove-numbered-after-heading`, `section-heading`, `remove-blank-paragraphs`, `heading-before-label`, `bracket-heading`, `merge-broken-paragraphs`, `unnumber-lists`, `insert-heading-after`, `book-title-to-paren`, `upper-case-heading`, `normalize`, `llm-section`, `fix-heading-name`, `heading-to-inline-label`, và `apply-sections` (mới: đổi tên nhãn `【...】` hoặc xoá mục `{remove: true}`). Mỗi action có `required` và `name` tuỳ chọn.

### Verify

Tách từ `QualityGateUtils`, ngưỡng mặc định theo `GatePolicy`: `has-text`, `has-han`, `text-blocks-kept`, `han-retention` (trừ chữ Hán bị xoá hoặc thay nhãn), `has-headings`, `failed-sections`, `block-ratio`, `untranslated`, `heading-levels-kept`, `headings-not-fewer`, `labels-kept` (mới), `docx-readable`.

Khi fail: `stop` dừng run (`GateInterceptor`), `keep-previous` giữ tài liệu trước step (`FallbackInterceptor`), `warn` chỉ ghi report.

### Cố định trong Java

- `ingest-document` và `read-source` luôn chạy đầu; `write-report` luôn chạy cuối, kể cả khi lỗi.
- Chuỗi interceptor giữ thứ tự hiện tại. Step cache key gồm `VERSION`, `id`, `engine`, model, config đã resolve và tài liệu đầu vào.
- Ràng buộc, kiểm khi load: tối đa một `translate`, `revise`, `dose-check`, `export-docx`; `ocr-correct` trước `translate`; `revise`, `dose-check` sau `translate`; `load-glossary` trước `translate`/`revise` nếu có `glossary`; `export-docx` cuối; `apply-sections` cần `sections`; `labels-kept` cần `apply-sections` trước đó; `mode: skill` cần provider `claude-cli`.
- Lỗi def báo trước khi tạo run folder: `Invalid definition <name>: steps[3].actions[2].pattern: <reason>`; CLI exit 1, plugin ném `ToolException`.

### Giao diện và cấu hình

Dev-desk (`TcmDocTransTool.params()`): `file` (bắt buộc), `definition` (`enum`, chọn từ danh sách, không upload) và `cache` (`enum` `default` | `on` | `off` | `refresh`; `default` lấy theo def, giá trị khác ghi đè def), giữ `zipOutputs`. Enum gồm def built-in (`tcm-textbook-vi`, `generic`) và `<dataDir>/definitions/*.yaml`, nên def riêng tham chiếu được prompt và glossary đặt cạnh nó.

CLI: `TcmDocTransApp <input>... --definition <name|path> [--out dir] [--cache on|off|refresh] [--steps id,...]` (mặc định `tcm-textbook-vi`; `--steps` để chạy một phần khi debug).

| Hiện nay | Mới |
| --- | --- |
| `--lang`, `targetLang` | `target-language` |
| `--steps`, `step-*` | `steps[].enabled` |
| `--<step>-<field>`, `TCM_LLM_*`, `llm-<step>-*`, `DEV_DESK_DEFAULT_*` | `steps[].llm` |
| `--skill`, `--claude-session`, `TCM_CLAUDE_SKILL*` | `translate.mode`, `skill`, `timeout-seconds`, `max-turns` |
| `--glossary`, `--glossary-dir`, `TCM_GLOSSARY_DIR` | `glossary` |
| `--cache`, `cache` | `cache` |

Step gọi LLM (`ocr-correct`, `translate`, `revise`, `markdown-actions` có `llm-section`) bắt buộc có `llm.provider` và `llm.model`; thiếu hoặc provider không hỗ trợ thì lỗi khi load. `effort`, `temperature`, `concurrency` không bắt buộc. Thiếu API key chỉ báo khi step cần đến nó. API key, base URL, `CLAUDE_CLI_*` ở env hoặc `llm.properties`, **không bao giờ đặt trong def**.

### `definitions/tcm-textbook-vi.yaml`

```yaml
name: tcm-textbook-vi
source-language: ZH
target-language: VI
glossary: [classpath:glossary/]
cache: on
steps:
  - id: correct-text
    engine: ocr-correct
    llm: {provider: deepseek, model: deepseek-v4-flash}
    verify: [{check: text-blocks-kept}, {check: han-retention, min: 0.95}]
  - id: scan-source
    engine: scan
  - id: structure
    engine: markdown-actions
    sections: {组成: Thành phần, 用法: Cách dùng, 功用: Công dụng, 主治: Chủ trị, 方解: Giải nghĩa bài thuốc,
               运用: Vận dụng lâm sàng, 附方: Các bài thuốc biến phương gia giảm,
               文献摘要: {remove: true}, 病案: {remove: true}}
    actions:
      - {action: strip-bold}
      - {action: chapter-title, level: 1, required: true}
      - {action: remove-numbered-after-heading, level: 1}
      - {action: section-heading, level: 2, required: true,
         pattern: '^第[\s\u3000]*[一二三四五六七八九十百\d]+[\s\u3000]*[节節][\s\u3000]*',
         title-from-next: '^(\p{IsHan}{1,8})剂[，,]'}
      - {action: remove-blank-paragraphs}
      - {action: heading-before-label, label: 组成, level: 3, required: true}
      - {action: bracket-heading, level: 4, required: true}
      - {action: apply-sections, level: 4}
      - {action: merge-broken-paragraphs}
      - {action: unnumber-lists}
    verify: [{check: has-headings, max-level: 3}, {check: han-retention, min: 0.80}]
  - id: glossary
    engine: load-glossary
  - id: translate
    engine: translate
    mode: sections
    llm: {provider: deepseek, model: deepseek-v4-flash}
    prompt: classpath:prompts/translate-tcm-text.md
    language-rules: classpath:prompts/translate-tcm-text.vi.md
    split: {section-level: 3, whole-section-level: 3, max-chunk-chars: 4000, max-whole-section-chars: 15000}
    verify:
      - {check: failed-sections, max: 0}
      - {check: block-ratio, min: 0.8, max: 1.25}
      - {check: untranslated, max: 0.05}
      - {check: labels-kept}
  - id: revise
    engine: revise
    prompt: classpath:prompts/revise-vietnamese.md
    llm: {provider: deepseek, model: deepseek-v4-flash, effort: medium}
    on-failure: keep-previous
    verify: [{check: failed-sections, max: 0}, {check: block-ratio, min: 0.8, max: 1.25}, {check: heading-levels-kept}]
  - id: layout
    engine: markdown-actions
    llm: {provider: deepseek, model: deepseek-v4-flash}
    actions:
      - {action: strip-bold}
      - {action: insert-heading-after, after-level: 1, level: 2, text: Đại cương}
      - {action: remove-blank-paragraphs}
      - {action: book-title-to-paren, level: 3}
      - {action: upper-case-heading, level: 3}
      - {action: normalize, preset: medical}
      - {action: llm-section, heading: Thành phần, level: 4, prompt: classpath:prompts/format-ingredients-table.md}
      - {action: llm-section, heading: Các bài thuốc biến phương gia giảm, level: 4, prompt: classpath:prompts/format-variant-formulas.md}
      - {action: fix-heading-name, level: 5}
      - {action: llm-section, heading: Cách dùng, level: 4, prompt: classpath:prompts/format-usage-instructions.md}
      - {action: normalize, preset: medical}
      - {action: heading-to-inline-label, level: 4, heading: Cách dùng, label: '* Lưu ý cách dùng: '}
    on-failure: keep-previous
    verify:
      - {check: headings-not-fewer, max-level: 3}
      - {check: untranslated, max: 0.05}
      - {check: failed-sections, max: 0, on-failure: warn}
  - id: scan-translation
    engine: scan
  - id: verify-doses
    engine: dose-check
  - id: export
    engine: export-docx
    file-suffix: tieng_Viet
    style: {body-font: Times New Roman, body-size: 13, line-spacing: 1.5}
    verify: [{check: docx-readable}]
```

### `definitions/generic.yaml`

```yaml
name: generic
target-language: EN
steps:
  - id: translate
    engine: translate
    llm: {provider: deepseek, model: deepseek-v4-flash}
    prompt: classpath:prompts/translate-generic.md
  - {id: export, engine: export-docx}
```

### Điền nhãn trước khi dịch

- `apply-sections` đặt tên đích khi def có step `translate` được bật.
- Prompt `translate` thêm quy tắc giữ nguyên heading đã ở ngôn ngữ đích.
- Sau mỗi section, `translate` trả lại nhãn đã điền nếu LLM viết khác (Claude skill kiểm tra cả tài liệu); `labels-kept` xác nhận.

Vị trí module: giữ `tool-doc-trans-tcm-core`, package `core.definition`. Đổi tên thành `tool-doc-trans-workflow` trong plan riêng, khi có def thứ hai dùng thật.

## Các bước

| Wave | Phase | Slot | Branch | Base |
| --- | --- | --- | --- | --- |
| 1 | Phase 1 | `java-workspace-3` | `feat/tcm-definition-schema` | `master` |
| 1 | Phase 2 | `java-workspace-4` | `feat/document-docx-template` | `master` |
| 2 | Phase 3 | `java-workspace-5` | `refactor/tcm-definition-pipeline` | Phase 1 |
| 3 | Phase 4 | `java-workspace-6` | `feat/tcm-revise-engine` | Phase 3 |
| 4 | Phase 5 | `java-workspace-3` (sync về `master` trước) | `feat/tcm-definition-export-design` | Phase 4 (+ Phase 2) |

Đổi tên hoặc xoá class thì sửa mọi doc nhắc đến nó (README module, `README.md` gốc, `tools/README.md`, `docs/subsystems/document-translation.md`, README plugin).

### Phase 1: schema, loader, recipe (chưa nối vào pipeline)

1. Thêm `jackson-dataformat-yaml` vào pom module.
2. `core.definition`: record (`TranslationDefinition`, `StepDefinition`, `VerifyDefinition`, `ActionDefinition`, `LlmDefinition`), enum (`EngineKind`, `CheckKind`, `ActionKind`, `FailurePolicy`), `DefinitionLoader`, `DefinitionValidator`.
3. `RecipeUtils` gồm `apply-sections`; chép logic `safe`/`required`/`sectionErrors` từ `FormatPipelineUtils`, chưa xoá code cũ.
4. `definitions/tcm-textbook-vi.yaml` (step `revise` tạm dùng `polish-vietnamese.md`), `definitions/generic.yaml`, `prompts/translate-generic.md`.
5. Test: mỗi lỗi validate một case; golden so tài liệu cuối của `structure` + `layout` với chuỗi `FormatPipelineUtils` hiện tại, fake `TextChat`.

### Phase 2: DOCX template (java-document, độc lập)

1. `MarkdownDocxConverterUtils`: thêm overload nhận `template` `.docx` (xoá body, giữ styles, numbering, header/footer, section properties); `nextAbstractNumId` sau id lớn nhất của template.
2. Test tạo template bằng POI, đọc lại file xuất.

### Phase 3: pipeline, CLI và dev-desk chạy theo def

Một phase vì bỏ `StepId` làm plugin không compile nếu tách riêng.

1. `TcmTranslationService` dựng `List<WorkflowStep>` từ `def.steps()` qua `EngineFactory`, tái dùng các class step; `GateInterceptor` / `FallbackInterceptor` theo `on-failure` của check.
2. `QualityGateUtils` tách thành hàm check theo `CheckKind`.
3. `StepChats`, `StepCaching`, `StepRecorder`, `TcmRunReport`, `TcmBatchReport` đổi khoá từ `StepId` sang `id`.
4. `translate`: trả lại nhãn đã điền, check `labels-kept`, thêm quy tắc heading vào `translate-tcm-text.md`. `revise` dùng `LlmMarkdownPolisher` và prompt cũ.
5. `TcmTranslationRequest(source, definition, outputDir, cacheMode, stepIds)`; CLI mới; thiết lập skill đọc từ def.
6. Plugin: `params()` còn `file`, `definition`, `cache`, `zipOutputs`.
7. Xoá `StepId`, `StepSelection`, `StepLlmOptions`, `StepModels`, `StepOverridesUtils`, env per-step trong `ChatSpecUtils`, `RebuildStructureStep`, `LocalizeHeadingsStep`, `FormatFormulasStep`, `FormatPipelineUtils`, `StepCacheKeyCompatibilityTest`.
8. Test: def TCM chạy hết bằng fake chat; `generic` trên `.md` tiếng Anh; ba kiểu `on-failure`; `--steps`; `LayerDependencyTest`; test plugin. README module và plugin.

### Phase 4: engine `revise`

1. `prompts/revise-vietnamese.md` (hiệu đính → diễn giải → giản lược; giữ quy tắc câu trích, "bài thuốc", số liệu, heading, số đoạn; 2-3 ví dụ), đổi def sang prompt này, xoá `polish-vietnamese.md`.
2. `LlmMarkdownPolisher` → `LlmMarkdownReviser.revise(document, glossary)`: section đổi heading hoặc đổi liều thì giữ bản cũ và ghi report; metric `rejected sections`; giữ nguyên thuật ngữ chuyên môn.
3. `core/glossary/GlossaryTargetUtils` (không phân biệt hoa thường, có ranh giới chữ, thuật ngữ dài thắng trước) và test.

### Phase 5: thiết kế DOCX từ def

1. `export-docx` đọc `style`, `template`, `file-suffix` (mặc định là tên `LanguageCode`).
2. Test: DOCX giữ style của template; def `generic` dùng style mặc định.

## Rủi ro

- Phase 3 rất lớn; nếu review khó thì tách service/engine và report/CLI/plugin thành hai branch chồng nhau.
- Catalogue có thể phình thành DSL. Quy tắc: chỉ thêm engine, action, check khi đã có code Java đứng sau.
- LLM có thể viết lại nhãn đã điền; không trả lại được thì `layout` không tìm thấy section.
- Text gửi LLM trộn tiếng Việt và tiếng Trung; chưa thử ảnh hưởng tới chất lượng dịch.
- Form không còn chọn LLM hay step: muốn đổi phải sửa def hoặc chép def vào `<dataDir>/definitions/`.
- Mọi tài liệu đã dịch phải dịch lại; dịch bằng Claude tốn thêm một lượt `revise`.

Chưa xác minh trong code:

- Enum trong `params()` có được tính lại sau khi thêm file vào `<dataDir>/definitions/` không (UI hoặc MCP có thể cache schema).
- `ClasspathGlossarySource` có nhận thư mục gốc khác `glossary/` không.
- POI có xoá được body của template mà giữ section properties không.

## Câu hỏi mở

1. Mode `revise`/`plain`, chú giải trong ngoặc? Đề xuất: chưa và không.

## Verification

- Mỗi phase: `mvn fmt:format`, `mvn -pl <module> -am test`; plugin: `mvn -pl modules/tool/tool-dev-desk/tool-dev-desk-plugins/plugin-tcm-book-trans -am test`.
- Không tốn tiền LLM: golden test, fake `TextChat`, def `generic`, test validator.
- Chạy thật một chương (tốn tiền LLM) chỉ khi được yêu cầu.
- `grep` không còn `StepId`, `refine-translation`, `polish-vietnamese`, `rebuild-structure`, `format-formulas`, `localize-headings`, `TCM_LLM_` ngoài `docs/plans`; skill `check-docs`.

## Kết quả

Chưa thực hiện.
