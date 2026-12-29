# java-cron

Cron expression helpers in `tungnn.tutor.java.infra.cron`, built on `cron-utils`:

- `CronUtils` works with any `CronDialect`: `UNIX`, `CRON4J`, `QUARTZ`, `SPRING`, `SPRING53` or `AWS`.
- `AwsCronUtils` offers the same operations for AWS EventBridge without the dialect argument.

## CronUtils

```java
ZonedDateTime referenceTime = ZonedDateTime.parse("2026-10-01T13:00:00Z");

CronUtils.isValid("0 12 * * 1-5", CronDialect.UNIX); // true
CronUtils.describe("0 12 * * *", CronDialect.UNIX, Locale.ENGLISH); // at 12:00

CronUtils.nextExecution("0 12 * * *", CronDialect.UNIX, referenceTime); // Optional[2026-10-02T12:00Z]
CronUtils.lastExecution("0 12 * * *", CronDialect.UNIX, referenceTime); // Optional[2026-10-01T12:00Z]
CronUtils.timeUntilNextExecution("0 12 * * *", CronDialect.UNIX, referenceTime); // Optional[PT23H]
CronUtils.timeSinceLastExecution("0 12 * * *", CronDialect.UNIX, referenceTime); // Optional[PT1H]
CronUtils.nextExecutions("0 12 * * *", CronDialect.UNIX, referenceTime, 3);
// [2026-10-02T12:00Z, 2026-10-03T12:00Z, 2026-10-04T12:00Z]

CronUtils.restrictToDateRange(
        "0 0 12 * * ?", CronDialect.QUARTZ, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 5)); // 0 0 12 1-5 10 ? 2026
CronUtils.restrictToDaysOfMonth(
        "0 0 12 * * ? *", CronDialect.QUARTZ, Set.of(15, 1), YearMonth.of(2026, 10)); // 0 0 12 1,15 10 ? 2026
CronUtils.convert("0 0 12 ? * MON-FRI", CronDialect.QUARTZ, CronDialect.UNIX); // 0 12 * * 1-5
```

`restrictToDateRange` and `restrictToDaysOfMonth` always write the year and set day-of-week to `?`, so the result runs only on the selected dates. They need a dialect with a year field, `QUARTZ` or `AWS`, and throw `IllegalArgumentException` for any other dialect, for an empty selection, for a `null` day and for a day that does not exist in the month, such as 29 February 2027.

`isValid` returns `false` for a `null` expression. The execution time methods throw `NullPointerException` for a `null` `referenceTime`.

`describe` without a `Locale` uses the default locale. `nextExecutions` returns an immutable list in ascending order. It is shorter than `count` when the schedule ends, empty when `count` is `0`, and a negative `count` throws `IllegalArgumentException`.

The other methods are built on `parse`, `executionTimeOf` and `evaluate`, which are public too. Use `executionTimeOf` to reuse one `ExecutionTime` for several queries:

```java
ExecutionTime executionTime = CronUtils.executionTimeOf("0 12 * * *", CronDialect.UNIX);
executionTime.nextExecution(referenceTime); // Optional[2026-10-02T12:00Z]
CronUtils.evaluate("0 12 * * *", CronDialect.UNIX, time -> time.isMatch(referenceTime)); // false
```

`convert` supports these pairs, and converting a dialect to itself only validates and normalizes the expression. Any other pair throws `IllegalArgumentException`:

| Source | Targets |
| --- | --- |
| `AWS` | `QUARTZ`, `UNIX` |
| `QUARTZ` | `AWS`, `UNIX`, `CRON4J`, `SPRING` |
| `UNIX` | `AWS`, `QUARTZ` |
| `CRON4J` | `QUARTZ` |
| `SPRING` | `QUARTZ` |

For another mapping, pass the result of `parse` to your own `CronMapper`.

## AwsCronUtils

`AwsCronUtils` handles the `cron(...)` expressions of EventBridge Scheduler and EventBridge rules. `rate()` and `at()` are not supported.

The fields are `minutes hours day-of-month month day-of-week year`. There is no seconds field, weekdays run from `1` (`SUN`) to `7` (`SAT`), and exactly one of day-of-month and day-of-week must be `?`. Every method that takes an AWS expression accepts both `cron(0 12 * * ? *)` and `0 12 * * ? *`.

```java
ZonedDateTime referenceTime = ZonedDateTime.parse("2026-10-01T13:00:00Z");

AwsCronUtils.isValid("cron(0 18 ? * MON-FRI *)"); // true
AwsCronUtils.describe("0 12 * * ? *", Locale.ENGLISH); // at 12:00

AwsCronUtils.nextExecution("cron(0 18 ? * MON-FRI *)", referenceTime); // Optional[2026-10-01T18:00Z]
AwsCronUtils.lastExecution("cron(0 18 ? * MON-FRI *)", referenceTime); // Optional[2026-09-30T18:00Z]
AwsCronUtils.timeUntilNextExecution("cron(0 18 ? * MON-FRI *)", referenceTime); // Optional[PT5H]
AwsCronUtils.timeSinceLastExecution("cron(0 18 ? * MON-FRI *)", referenceTime); // Optional[PT19H]
AwsCronUtils.nextExecutions("0 18 ? * MON-FRI *", referenceTime, 3);
// [2026-10-01T18:00Z, 2026-10-02T18:00Z, 2026-10-05T18:00Z]

AwsCronUtils.restrictToDateRange("0 12 ? * MON-FRI *", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 5)); // 0 12 1-5 10 ? 2026
AwsCronUtils.restrictToDaysOfMonth("0 12 * * ? *", Set.of(1, 15), YearMonth.of(2026, 10)); // 0 12 1,15 10 ? 2026

AwsCronUtils.toQuartz("0 18 ? * MON-FRI *"); // 0 0 18 ? * MON-FRI *
AwsCronUtils.fromQuartz("0 0 18 ? * MON-FRI *"); // 0 18 ? * MON-FRI *
AwsCronUtils.toUnix("0 18 ? * MON-FRI *"); // 0 18 * * 1-5
AwsCronUtils.fromUnix("0 18 * * 1-5"); // 0 18 ? * 2-6 *
AwsCronUtils.wrapInCronFunction("0 12 * * ? *"); // cron(0 12 * * ? *)
```

Conversion throws `IllegalArgumentException` when the target cannot express the source:

- `toQuartz`: years after 2099.
- `fromQuartz`: seconds other than `0`.
- `toUnix`: a year other than `*`, `L`, `W` or `#`.
- `fromUnix`: both day fields restricted, weekday steps without an end (`1/2`), weekday ranges ending in `7`.

## Limitations

- Conversions from `QUARTZ` to `CRON4J` can silently drop seconds and year.
- A range that wraps around is accepted only in AWS minutes and hours, without a step (`20-2` means `20-23,0-2`). It is evaluated per calendar day, so `20-2` with `MON-FRI` runs on Monday at 00:00 but not on Saturday at 00:00. This may differ from AWS.
- Daylight saving time is not adjusted. When a time occurs twice, a schedule at a fixed hour returns the first occurrence, while EventBridge Scheduler runs at the second one.
- `describe` comes from `cron-utils` and can be wrong for `L` in a list, for weekday steps (`*/2`) and for `#`.
