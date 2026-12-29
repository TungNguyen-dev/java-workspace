# Plan: Tối ưu và chuẩn hoá java-cron

> Trạng thái: Done · Cập nhật: 2026-12-29 · Module: `modules/java/java-infra/java-component/java-cron`, `modules/benchmark/java-benchmark`

## Context

`java-cron` (`CronUtils`, `AwsCronUtils`) chưa có module nào phụ thuộc, nên đổi API hay hành vi chỉ ảnh hưởng chính module. Khảo sát cho thấy ba nhóm vấn đề.

Lỗi hành vi (đã kiểm chứng bằng probe hoặc đọc code):

- `generateCronFor*` âm thầm bỏ year khi dialect không có field year (UNIX, CRON4J, SPRING, SPRING53) hoặc base QUARTZ không ghi year, nên biểu thức chạy lại mỗi năm.
- UNIX/CRON4J/SPRING53 giữ day-of-week gốc, thành ngữ nghĩa OR: lần chạy có thể nằm ngoài các ngày đã chọn.
- Ngày không tồn tại (31/2) vẫn sinh biểu thức, không bao giờ chạy.
- `isValid(null)` ném NPE; `fromTime = null` ném NPE không có message.

Hiệu năng: mỗi lần gọi dựng lại parser rồi parse và tạo `ExecutionTime`; vài đường parse hai lần. Cache parser chỉ lợi vài µs, lợi lớn hơn nằm ở việc cho caller tái dùng `ExecutionTime` (số đo microbench thô, chưa phải JMH).

Chuẩn hoá: comment `//` trên đầu method và section header; test dùng JUnit `Assertions` thay vì AssertJ; thiếu test cho phần lớn API của `CronUtils`; hai hàm quyết định `?` khác nhau; README chỉ mô tả phần AWS.

## Hướng làm

Nguyên tắc:

- Không còn comment `//` nào trong `java-cron` (kể cả comment giải thích trong `AwsCronUtils`); ý nghĩa nằm ở tên method, biến, hằng và tên test. Giữ Javadoc của `package-info.java`.
- Một lõi generic nhận `CronDialect`, sau đó mới tới các method convenience chỉ uỷ quyền vào lõi, không lặp logic.
- Chưa module nào phụ thuộc `java-cron`, nên đổi tên thẳng, không giữ alias cũ.

`CronDialect` là enum mới (`UNIX`, `CRON4J`, `QUARTZ`, `SPRING`, `SPRING53`, `AWS`), giữ definition, parser đã cache, bước chuẩn hoá input và khả năng (`year`, `?`) của từng dialect. Nhờ đó bỏ được hai đường song song `CronType` / `CronDefinition`.

Lõi generic trong `CronUtils`:

```java
public static Cron parse(String expression, CronDialect dialect)
public static ExecutionTime executionTimeOf(String expression, CronDialect dialect)
public static <T> T evaluate(String expression, CronDialect dialect, Function<ExecutionTime, T> query)
public static String convert(String expression, CronDialect source, CronDialect target)
private static String restrictDates(String expression, CronDialect dialect, FieldExpression daysOfMonth, YearMonth yearMonth)
```

`convert` chỉ nhận các cặp đang hỗ trợ (`AWS` với `QUARTZ`, `UNIX`) và các cặp `cron-utils` có mapper sẵn; cặp khác ném `IllegalArgumentException`.

Method convenience:

| Method | Dựa trên |
| --- | --- |
| `isValid`, `describe` | `parse` |
| `nextExecution`, `lastExecution`, `timeUntilNextExecution`, `timeSinceLastExecution` | `evaluate` |
| `nextExecutions(expression, dialect, referenceTime, count)` (mới) | `executionTimeOf` |
| `restrictToDateRange`, `restrictToDaysOfMonth` | `restrictDates` |
| `AwsCronUtils`: cùng tên như trên, không cần `dialect` | `CronUtils` với `CronDialect.AWS` |
| `AwsCronUtils.toQuartz`, `fromQuartz`, `toUnix`, `fromUnix` | `convert` |

Đổi tên:

| Hiện tại | Mới |
| --- | --- |
| `parseAndValidate` | `parse` |
| `migrate(..., CronMapper)` | `convert(..., source, target)` |
| `getNextExecution`, `getLastExecution` | `nextExecution`, `lastExecution` |
| `getTimeToNextExecution` | `timeUntilNextExecution` |
| `getTimeFromLastExecution` | `timeSinceLastExecution` |
| `generateCronForDateRanges` | `restrictToDateRange` |
| `generateCronForDayOfMonths(..., month, year)` | `restrictToDaysOfMonth(..., YearMonth)` |
| `toAwsExpression` | `wrapInCronFunction` |
| `fromTime` | `referenceTime` |
| `closeSteps` | `boundOpenStepsToSaturday` |
| `rejectAmbiguousUnixDays` | `rejectOpenStepsAndRangesEndingOnSunday` |
| `unwrapRanges`, `span` | `splitWrapAroundRanges`, `formatRange` |
| `withQuestionMark` | `markUnrestrictedDayAsQuestionMark` |

## Các bước

| Phase | Slot | Branch | Phụ thuộc |
| --- | --- | --- | --- |
| 1: dọn comment, đặt tên, test | `java-workspace-2` | `refactor/cron-standardize` | — |
| 2: lõi generic | `java-workspace-3` | `refactor/cron-generic-core` | Phase 1 |
| 3: convenience | `java-workspace-4` | `refactor/cron-convenience` | Phase 2 |
| 4: sửa lỗi | `java-workspace-5` | `fix/cron-generate-semantics` | Phase 3 |
| 5: benchmark (tuỳ chọn) | `java-workspace-6` | `feat/cron-benchmark` | Phase 3 |

### Phase 1: dọn comment, đặt tên, test (không đổi hành vi)

1. Thêm test khoá hành vi cho `parseAndValidate`, `isValid`, `describe`, `migrate` và bốn hàm execution time; chuyển test sang AssertJ.
2. Xoá toàn bộ comment `//`; đổi tên method private, biến và hằng; tách method để tên thay cho comment.
3. Commit plan này và dòng index.

### Phase 2: lõi generic (đổi API, không đổi kết quả)

1. Thêm `CronDialect` với definition và parser cache dạng immutable.
2. Viết `parse`, `executionTimeOf`, `evaluate`, `convert`, `restrictDates`; bỏ parse hai lần.
3. Chuyển logic riêng của AWS (chuẩn hoá, mapping) vào sau `CronDialect` và `convert`.
4. Test cho từng method generic và một test đa luồng.

> **Comment (2026-12-29, từ Phase 1):** PR #47 đã squash merge; `mvn verify` trên máy này lỗi ở 7 test Testcontainers ngoài module vì không lấy được Docker image; tham số `fromTime` đổi tên ở Phase 3.
> **Comment (2026-12-29, từ Phase 2):** Chạy `mvn -B -ntp verify` ở Phase 2 thì toàn bộ module pass (BUILD SUCCESS), không gặp lại lỗi Testcontainers.
> **Comment (2026-12-29, từ Phase 2):** `convert` hỗ trợ `AWS`↔`QUARTZ`, `AWS`↔`UNIX`, `QUARTZ`↔`UNIX`, `QUARTZ`↔`CRON4J`, `QUARTZ`↔`SPRING` (theo các factory của `CronMapper`; `SPRING53` không có). `source == target` chỉ validate và trả dạng chuẩn hoá, tương đương `CronMapper.sameCron`.
> **Comment (2026-12-29, từ Phase 2):** Các cặp dùng mapper của `cron-utils` không parse lại kết quả và có thể âm thầm mất dữ liệu (ví dụ `QUARTZ` sang `CRON4J` bỏ seconds và year); nên quyết định ở Phase 4.
> **Comment (2026-12-29, từ Phase 2):** `CronDialect.replacesDayOfWeekWithQuestionMark` vẫn là `false` cho `SPRING53` để giữ hành vi cũ, Phase 4 đổi ở đây. Logic riêng của AWS nằm trong `AwsDialectUtils`; các overload package-private `generateCronFor*(…, CronDialect, …)` để Phase 3 đổi thành `restrictToDateRange` và `restrictToDaysOfMonth`.

### Phase 3: convenience (đổi tên API public)

1. Viết các method convenience theo bảng trên, xoá tên cũ.
2. `AwsCronUtils` chỉ còn uỷ quyền.
3. Cập nhật test theo tên mới, giữ nguyên giá trị kỳ vọng; README mô tả cả hai class.

> **Comment (2026-12-29, từ Phase 3):** `restrictToDaysOfMonth` nhận `YearMonth` nên test message `month must be between 1 and 12` được thay bằng test `yearMonth must not be null`; month ngoài khoảng giờ ném `DateTimeException` ngay khi caller tạo `YearMonth`.
> **Comment (2026-12-29, từ Phase 3):** `migrate` với `CronMapper` tuỳ biến không còn method riêng; vẫn viết được bằng `mapper.map(CronUtils.parse(expression, dialect)).asString()`.
> **Comment (2026-12-29, từ Phase 3):** `nextExecutions` vẫn validate expression khi `count = 0` và chưa kiểm tra `referenceTime` null (với `count = 0` và `null` trả list rỗng hoặc NPE tuỳ thư viện); Phase 4 thêm `requireNonNull` cho cả method này.
> **Comment (2026-12-29, từ Phase 3):** `AwsCronUtils.restrictTo*` không còn normalize trước khi validate ngày, nên khi cả expression lẫn ngày đều sai thì lỗi về ngày được ném trước và message lỗi parse hiện expression gốc.

### Phase 4: sửa lỗi (đổi hành vi)

1. Luôn pin year khi dialect có field year; ngược lại ném lỗi.
2. SPRING53 nhận `?`; dialect không hỗ trợ `?` đặt day-of-week `*`.
3. Kiểm tra ngày theo `YearMonth`.
4. `isValid(null)` trả `false`; `Objects.requireNonNull` cho `referenceTime`; message riêng cho phần tử `null`.
5. Mỗi lỗi một test hồi quy, cập nhật README; commit `fix(cron)!:` kèm `BREAKING CHANGE`; điền Kết quả.

> **Comment (2026-12-29, từ Phase 2):** `convert` `QUARTZ` sang `CRON4J` âm thầm bỏ seconds và year (`30 0 10 ? * MON 2026` thành `0 10 * * 1`); kết quả từ mapper của thư viện không được parse lại; đang chờ người dùng quyết định.

> **Comment (2026-12-29, từ Phase 4):** Chỉ `QUARTZ` và `AWS` có field year và cả hai đều dùng `?`, nên sau khi từ chối dialect không có year thì nhánh đặt day-of-week `*` và cờ `replacesDayOfWeekWithQuestionMark` thành dead code. Đã xoá cờ cùng method public `CronDialect.replacesDayOfWeekWithQuestionMark()`; `restrictDates` luôn đặt `?`. Vì vậy mục 2 không cần đổi gì riêng cho `SPRING53`.
> **Comment (2026-12-29, từ Phase 4):** `isValid(null, null)` vẫn ném NPE `dialect must not be null`. Các message cũ `dayOfMonths ...` được giữ nguyên, chỉ message mới dùng `daysOfMonth`.
> **Comment (2026-12-29, từ Phase 4):** Chưa đổi `convert` mất dữ liệu (`QUARTZ` sang `CRON4J`), vẫn chờ người dùng quyết định. Phase 5 chưa làm nên plan giữ `Active` và chưa điền Kết quả.

### Phase 5: JMH benchmark (tuỳ chọn)

1. Thêm `CronBenchmark` vào `java-benchmark`, so sánh `nextExecution` với `ExecutionTime` tái dùng; cập nhật README.

Ngoài phạm vi: `describe` sai với `*/2`, `convert` AWS sang UNIX trả `0/15`, chấp nhận `1|2` ở UNIX, đối chiếu range vòng, DST và `L-3` với AWS thật.

## Verification

```bash
mvn fmt:format
mvn -pl modules/java/java-infra/java-component/java-cron -am test
mvn -B -ntp verify
```

Phase 5 thêm:

```bash
mvn -pl modules/benchmark/java-benchmark -am clean package -DskipTests
mvn -pl modules/workspace-rules -am test
```

## Kết quả

Cả 5 Phase đã làm xong:

| Phase | Pull request | Nội dung |
| --- | --- | --- |
| 1 | PR #47 | Bỏ comment `//`, đặt tên lại, bổ sung test và chuyển sang AssertJ |
| 2 | PR #49 | `CronDialect` và lõi generic trong `CronUtils` |
| 3 | PR #50 | Method convenience, đổi tên API public, `AwsCronUtils` chỉ uỷ quyền |
| 4 | PR #51 | Pin year và day-of-week khi giới hạn ngày, sửa xử lý `null` và ngày không tồn tại |
| 5 | PR #52 | `CronBenchmark` trong `java-benchmark` |

Benchmark (chạy ngắn, chỉ mang tính tham khảo): dùng lại `ExecutionTime` tốn khoảng 20-22 µs/op, parse mỗi lần gọi tốn khoảng 49 µs/op. Số đo, máy và cấu hình JMH: [README java-benchmark](../../modules/benchmark/java-benchmark/README.md#results).

Lệch so với plan:

- `convert` hỗ trợ `AWS`↔`QUARTZ`, `AWS`↔`UNIX`, `QUARTZ`↔`UNIX`, `QUARTZ`↔`CRON4J`, `QUARTZ`↔`SPRING`; `SPRING53` không có cặp nào. Logic riêng của AWS nằm trong `AwsDialectUtils`.
- `migrate` với `CronMapper` tuỳ biến không còn method riêng; caller gọi `mapper.map(CronUtils.parse(expression, dialect)).asString()`.
- `restrictToDaysOfMonth` nhận `YearMonth`, nên test message `month must be between 1 and 12` được thay bằng test `yearMonth must not be null`.
- `AwsCronUtils.restrictTo*` không còn normalize trước khi validate ngày: khi cả expression lẫn ngày đều sai, lỗi về ngày được ném trước.
- Chỉ `QUARTZ` và `AWS` có field year và cả hai dùng `?`, nên nhánh đặt day-of-week `*` và method `CronDialect.replacesDayOfWeekWithQuestionMark()` đã bị xoá; `SPRING53` không cần đổi riêng.
- `isValid(null, null)` vẫn ném NPE `dialect must not be null`; các message cũ `dayOfMonths ...` được giữ nguyên.
- 7 test Testcontainers ngoài module lỗi khi verify ở Phase 1 do không lấy được Docker image; từ Phase 2 không gặp lại.

Còn mở:

- `convert` `QUARTZ` sang `CRON4J` vẫn âm thầm bỏ seconds và year, và kết quả từ mapper của `cron-utils` không được parse lại: chờ người dùng quyết định.
- Chưa đối chiếu với AWS thật (gồm range vòng, DST, `L-3`).
- Các mục ngoài phạm vi: `describe` sai với `*/2`, `convert` AWS sang UNIX trả `0/15`, UNIX chấp nhận `1|2`.
