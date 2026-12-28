# java-cron-expression

Cron expression helpers in `tungnn.tutor.java.infra.cron`: `CronUtils` and `AwsCronUtils`.

## AWS EventBridge

`AwsCronUtils` handles the `cron(...)` expressions of EventBridge Scheduler and EventBridge rules. `rate()` and `at()` are not supported.

The fields are `minutes hours day-of-month month day-of-week year`. There is no seconds field, weekdays run from `1` (`SUN`) to `7` (`SAT`), and exactly one of day-of-month and day-of-week must be `?`. Every method accepts both `cron(0 12 * * ? *)` and `0 12 * * ? *`.

```java
AwsCronUtils.getNextExecution("cron(0 18 ? * MON-FRI *)", ZonedDateTime.now(ZoneOffset.UTC));
AwsCronUtils.generateCronForDayOfMonths("0 12 * * ? *", Set.of(1, 15), 10, 2026); // 0 12 1,15 10 ? 2026
AwsCronUtils.toQuartz("0 18 ? * MON-FRI *"); // 0 0 18 ? * MON-FRI *
AwsCronUtils.toUnix("0 18 ? * MON-FRI *"); // 0 18 * * 1-5
AwsCronUtils.toAwsExpression("0 12 * * ? *"); // cron(0 12 * * ? *)
```

Mapping throws `IllegalArgumentException` when the target cannot express the source:

- `toQuartz`: years after 2099.
- `fromQuartz`: seconds other than `0`.
- `toUnix`: a year other than `*`, `L`, `W` or `#`.
- `fromUnix`: both day fields restricted, weekday steps without an end (`1/2`), weekday ranges ending in `7`.

Limitations:

- A range that wraps around is accepted only in minutes and hours, without a step (`20-2` means `20-23,0-2`). It is evaluated per calendar day, so `20-2` with `MON-FRI` runs on Monday at 00:00 but not on Saturday at 00:00. This may differ from AWS.
- Daylight saving time is not adjusted. When a time occurs twice, these helpers return the first occurrence, while EventBridge Scheduler runs at the second one.
- `describe` comes from `cron-utils` and can be wrong for `L` in a list, for weekday steps (`*/2`) and for `#`.
- `generateCronForDateRanges` and `generateCronForDayOfMonths` replace the original day-of-week with `?`.

