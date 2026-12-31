# Plan: Utils parse argument/option dùng chung

> Trạng thái: Done · Cập nhật: 2026-12-31 · Module: `modules/java/java-base/java-foundation`, `modules/java/java-infra/java-composite/java-ai`, `modules/java/java-infra/java-composite/java-embedding`, `modules/tool/tool-core/*`

## Context

10 app trong `tool-core` và `ConnectionUtils.ConnectionArgsUtils` tự viết vòng lặp parse args, hành vi lệch nhau: 3 kiểu message khi thiếu value, `FinanceSyncApp` ném `ArrayIndexOutOfBoundsException`, `TodoApp` lặng lẽ bỏ qua option lạ, `CitationCheckApp` coi `--nope` là tên file. Mục tiêu: một utils tự viết (không thêm dependency) trong `java-foundation`, rồi chuyển các app sang dùng nó.

Ngoài phạm vi: `ReportService` (không parse argv), demo kafka/mail/`java-core` (chỉ đọc theo vị trí), Spring `*Application`, plugin Dev Desk (không nhận argv).

## Hướng làm

Viết utils trong `java-foundation`, chuyển từng app theo Phase.

### API (`tungnn.tutor.java.foundation.cli`)

```java
public final class ArgsUtils {
    public static ParsedArgs parse(String[] args, ArgsSpec spec)
    public static boolean isHelp(String[] args)        // đúng một "--help" hoặc "-h"
}
public final class ArgsSpec {
    public static Builder builder()
    public static ArgsSpec ofCommands(Map<String, ArgsSpec> commands)   // subcommand
    // Builder: flag(names), value(names | Collection), dynamicValues(Predicate<String>),
    //          requires(parent, children...), noPositionals(), positionalsFirst(), secret(), build()
}
public final class ParsedArgs {
    String command(); List<String> positionals();
    boolean flag(String); boolean has(String);
    String value(String); String value(String, String fallback);
    List<String> values(String);                 // option lặp lại
    List<String> list(String);                   // "a,b,c"
    Map<String, String> map(String);             // "provider=claude,model=x"
    List<OptionValue> options();                 // theo thứ tự xuất hiện
    record OptionValue(String name, String value) {}
}
```

`java-ai` thêm `LlmOptions.FIELDS`, `LlmOptions.from(ParsedArgs)` và `from(ParsedArgs, UnaryOperator<String> optionOfField)` (`java-foundation` không được phụ thuộc `java-ai`).

### Hành vi biên

- Token bắt đầu bằng `-` (trừ đúng `-`) là option; sau `--` mọi token là positional.
- Option lạ: `Unknown option: --x`, cắt ở `=`, không bao giờ in value.
- `--name=value` dùng được cho value option. Flag kèm `=`: `Option --x does not take a value`.
- `Missing value for --x` khi hết args, hoặc token kế tiếp là option đã khai báo hay `--`. Token bắt đầu bằng `-` nhưng không phải option đã khai báo vẫn là value.
- Option lặp: `value` lấy giá trị cuối, `values` lấy tất cả.
- `noPositionals()`: `Unexpected argument: <token>`; với `secret()`: `Unexpected argument: every value must follow an option` (không in token).
- `requires`: `Option --to needs --translate`. `ofCommands`: `Missing command`, `Unknown command: x`.
- `map()` sai dạng: `Invalid value for --x: expected key=value[,key=value]`; key trùng: `Duplicate key 'k' in --x`.
- Lỗi cú pháp là `IllegalArgumentException` (giữ nguyên các `catch` và exit code). Hỏi tên chưa khai báo hoặc spec sai là `IllegalStateException`.
- Không làm: short option ngoài `-h`, option bắt buộc, sinh usage text.
- `map()` là khả năng của utils; chưa app nào đổi cú pháp để dùng nó.

### Phân công

| Wave | Phase | Slot | Branch | Base |
| --- | --- | --- | --- | --- |
| 1 | Phase 1 | `java-workspace-2` | `feat/cli-args-utils` | `origin/master` |
| 2 | Phase 2 | `java-workspace-3` | `refactor/cli-args-crawler-price` | Phase 1 |
| 2 | Phase 3 | `java-workspace-4` | `refactor/cli-args-subtitle-tcm` | Phase 1 |
| 2 | Phase 4 | `java-workspace-5` | `refactor/cli-args-commands` | Phase 1 |
| 2 | Phase 5 | `java-workspace-6` | `refactor/cli-args-simple-apps` | Phase 1 |

Theo lần kiểm tra lúc lập plan, cả 6 slot đều trống; chạy lại `.claude/scripts/slots.sh status` trước khi giao. Mỗi task một agent `coder`, mở PR; PR của wave 2 có base `feat/cli-args-utils`, sau khi Phase 1 merge thì rebase lên `master` và đổi target. Được merge theo quy tắc trong `CLAUDE.md` của workspace.

### Ràng buộc chung cho mọi Phase

- Không Javadoc (trừ `package-info.java`); message tiếng Anh; class tiện ích tên `*Utils`, `final`, constructor private.
- Giữ cú pháp dòng lệnh, `USAGE`, exit code, trừ các mục ở "Thay đổi hành vi".
- Build với `-am`, `mvn fmt:format`, Conventional Commits. Không đọc `dev.env`, `*.env`, `storage/`, `.data/`.
- Wave 2 không sửa `foundation/cli`, plan hay index; thiếu gì thì báo lại để sửa trên `feat/cli-args-utils`.

## Các bước

### Phase 1: package `cli` và `ConnectionArgsUtils`

- Lưu plan này vào `docs/plans/2026-12-31-cli-args-utils.md`, thêm dòng index trong `docs/plans/README.md`.
- Tạo `ArgsUtils`, `ArgsSpec`, `ParsedArgs`, `package-info.java`; `ArgsUtilsTest` phủ từng mục "Hành vi biên".
- `ConnectionArgsUtils.parse` dùng utils (`noPositionals().secret()`), giữ `requireOption`, `promptPassword`, `USAGE`, comment; `ConnectionArgsUtilsTest` pass không sửa assertion.
- `DbSchemaApp` dùng `ArgsUtils.isHelp`.
- `LlmOptions`: thêm `FIELDS`, `from(...)` và test (chưa xoá `isOption`/`withOption`).
- Docs: `java-foundation/README.md` (mục `cli`), `docs/guides/conventions.md` (CLI mới dùng `ArgsUtils`).
- Verify: `mvn -pl modules/java/java-base/java-foundation,modules/java/java-infra/java-composite/java-ai -am test`; `mvn -pl modules/tool/tool-core/tool-db-schema-core,modules/java/java-infra/java-component/java-jasper,modules/java/java-infra/java-component/java-liquibase -am test`; `mvn -pl modules/workspace-rules test`.

### Phase 2: `CrawlerApp`, `PriceCompareApp`

> **Comment (2026-12-31, from Phase 1):** Các hành vi plan chưa nêu: `flag()` chỉ nhận flag đã khai báo, còn `value()`/`values()`/`list()`/`map()` chỉ nhận value option, dùng sai loại ném `IllegalStateException`; `command()` trên spec không có subcommand cũng ném `IllegalStateException`; `ofCommands` không nhận map rỗng hay lệnh lồng nhau, lệnh lạ bắt đầu bằng `-` bị cắt ở `=`; `map()` strip key và value, cho phép value rỗng, đọc lần xuất hiện cuối; `positionalsFirst()` từ chối cả positional sau `--` nếu đã có option.

- `CrawlerApp`: `value("course","spec","out","drivers","folder","template")`, `value(LlmOptions.FIELDS)`, `flag("vault")`; giữ `parseDrivers` và default. `CrawlerAppTest` không đổi.
- `PriceCompareApp`: `input, sources, top, out, config, drivers`, LLM, flag `headless`; `sources` dùng `list()`. Thêm `PriceCompareAppTest` cho `parse`. Thêm `java-foundation` vào pom.
- Xoá `LlmOptions.isOption`/`withOption`, sửa `LlmOptionsTest`.
- Verify: `mvn -pl modules/tool/tool-core/tool-crawler-core,modules/tool/tool-core/tool-price-compare-core -am test`; `mvn -pl modules/java/java-infra/java-composite/java-ai -am -amd -DskipTests verify`.

### Phase 3: `SubtitleApp`, `TcmDocTransApp`

- `SubtitleApp`: `requires("translate","to","provider","llm-model","effort","temperature")`; `LlmOptions.from(parsed, ...)` đổi `model` thành `llm-model`.
- `TcmDocTransApp`: `positionalsFirst()`, `dynamicValues` cho `--<step>-<field>`, duyệt `options()` rồi gọi `StepLlmOptions.with`; bỏ nhánh `--cache=` riêng. Sửa assertion ở `TcmDocTransAppTest` dòng 72, 109. Thêm `java-foundation` vào pom.
- Verify: `mvn -pl modules/tool/tool-core/tool-subtitle-core,modules/tool/tool-core/tool-doc-trans-tcm-core -am test`; `mvn -pl modules/tool/tool-dev-desk/tool-dev-desk-plugins/plugin-tcm-book-trans -am test`.

### Phase 4: `TodoApp`, `FinanceSyncApp` (subcommand)

- `TodoApp`: `ofCommands` cho `list/add/done/undone/edit/delete`, mỗi lệnh chỉ nhận option của nó; giữ helper `date()`, `id()`; test option sai lệnh; cập nhật README.
- `FinanceSyncApp`: `ofCommands` cho `sync` (`config, source`, flag `dry-run`) và `note` (`config, date`); tách `parse` để test; ngày sai thành `Invalid date for --date`; thêm `FinanceSyncAppTest`.
- Thêm `java-foundation` vào pom của cả hai module (`tool-todo-core` hiện chưa có dependency nào).
- Verify: `mvn -pl modules/tool/tool-core/tool-todo-core,modules/tool/tool-core/tool-finance-sync-core -am test`; package và chạy thử shade jar của `tool-todo-core`.

### Phase 5: `AiHistoryApp`, `AiUsageApp`, `CitationCheckApp`, `EmbeddingCli`

- `AiHistoryApp`, `AiUsageApp`: spec với `noPositionals()`, bỏ `parse` riêng; `AiUsageApp` dùng `isHelp` và thêm `java-foundation` vào pom.
- `CitationCheckApp`: `value("out")`, `flag("offline")`; nhiều file vẫn lấy file cuối.
- `EmbeddingCli` (`java-embedding`): `ofCommands` cho `ingest/search/ask`, parse trước khi tạo vector store; thêm `EmbeddingCliTest`.
- Verify: `mvn -pl modules/tool/tool-core/tool-ai-history-core,modules/tool/tool-core/tool-ai-usage-core,modules/tool/tool-core/tool-citation-check-core,modules/java/java-infra/java-composite/java-embedding -am test`.

### Thay đổi hành vi (chủ ý)

- Mọi app nhận thêm `--name=value` và `--`; `--out --vault` báo thiếu value thay vì nuốt `--vault`.
- `PriceCompareApp`, `TcmDocTransApp`: message thiếu value thành `Missing value for --x`. `TcmDocTransApp`: positional sau option thành `Unexpected argument`.
- `AiHistoryApp`, `AiUsageApp`: `Unknown argument` thành `Unknown option` / `Unexpected argument`.
- `SubtitleApp`: `Translation options need --translate` thành `Option --to needs --translate`.
- `TodoApp`, `CitationCheckApp`, `EmbeddingCli`: option lạ bị báo lỗi thay vì bị bỏ qua hoặc coi là file.
- `FinanceSyncApp`: thiếu value hoặc ngày sai in message + `USAGE`, exit 2, thay vì stack trace.

### Rủi ro

- API Phase 1 là điểm nghẽn: sửa `foundation/cli` ở nhiều slot sẽ xung đột.
- Value trùng tên option đã khai báo phải viết dạng `--text=--due`.
- Token lạ bắt đầu bằng `-` vẫn bị in trong `Unknown option` (như `ConnectionArgsUtils` hiện nay).

## Verification

Sau khi merge hết: `mvn -B -ntp verify` trên `master`, và `grep` không còn `withOption`/`isOption` của `LlmOptions`.

## Kết quả

Xong cả 5 Phase (PR #58, #61, #62, #63, #65, đã merge); `mvn verify` toàn repo pass. Chưa chạy các app end-to-end với DB, LLM hay vector store thật.

Khác với "Thay đổi hành vi" ở trên:

- Token bắt đầu bằng một dấu `-` (ví dụ mô tả task `"- foo"`) ở `TodoApp`, `SubtitleApp`, `PriceCompareApp`, `EmbeddingCli` nay là `Unknown option`; dùng `--` đứng trước.
- `FinanceSyncApp` in thêm `Missing command` / `Unknown command` trước `USAGE`.
- `EmbeddingCli` vẫn bỏ qua positional thừa (chưa quyết có báo lỗi không).
