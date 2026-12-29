# java-benchmark

JMH benchmarks of workspace code. Root package: `tungnn.tutor.java.benchmark`.

To measure a module, add it as a dependency in `pom.xml`. Allowed: `tool`, `composite`, `component` and `base` modules (checked by `LayerRulesTest`).

| Class | Content |
| --- | --- |
| `JMH_01_HelloWorld` | Minimal JMH benchmark with its own `main` runner |
| `CronBenchmark` | Next execution time of a `java-cron` expression: parsed on every call (`CronUtils.nextExecution`, `AwsCronUtils.nextExecution`) or queried from a reused `ExecutionTime` (`CronUtils.executionTimeOf`) |

## Run

Run `JMH_01_HelloWorld` from the IDE, or build the shaded jar with `mvn -pl modules/benchmark/java-benchmark -am clean package -DskipTests` and run it with `java -jar`.

To run one class, pass its name as a filter:

```bash
java -jar modules/benchmark/java-benchmark/target/benchmarks.jar CronBenchmark
```

## Results

### CronBenchmark

Measured on 2026-12-29 on an Intel Core i9-9880H (16 logical CPUs, 16 GB), macOS 14.2.1 x86_64, Oracle JDK 25.0.2, JMH 1.37. Settings: average time, 1 thread, 2 forks, 3 warmup and 5 measurement iterations of 1 s each. The error is the 99.9% confidence interval.

| Dialect | Expression | Parse every call (us/op) | Reused `ExecutionTime` (us/op) |
| --- | --- | --- | --- |
| `QUARTZ` | `0 0/15 9-17 ? * MON-FRI` | 49.133 ± 1.475 | 21.977 ± 0.920 |
| `AWS` | `0/15 9-17 ? * MON-FRI *` | 49.497 ± 2.154 | 20.472 ± 0.470 |

These short runs on a developer machine with other programs running are indicative only. They cover one expression per dialect and one reference time (`2026-10-01T13:00:00Z`).
