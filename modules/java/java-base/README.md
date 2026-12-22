# java-base

Foundation modules of the workspace. The root pom hands `java-logging` and `java-testing` to every module.

| Module | Content | Root package |
| --- | --- | --- |
| `java-base-starter` | Build settings shared by the root pom, `java-logging` and `java-testing` | none |
| [`java-logging`](java-logging/README.md) | Shared logging stack and `log4j2.xml` | none |
| [`java-testing`](java-testing/README.md) | Shared test dependencies, configuration and helpers | `tungnn.tutor.java.testing` |
| [`java-foundation`](java-foundation/README.md) | Reusable utilities without third-party dependencies | `tungnn.tutor.java.foundation` |
| [`java-benchmark`](java-benchmark/README.md) | JMH benchmarks | `tungnn.tutor.java.benchmark` |

Rule: a module in `java-base` depends on nothing outside `java-base`.
