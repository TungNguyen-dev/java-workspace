# java-core

| Module | Content | Root package |
| --- | --- | --- |
| `java-parent` | Build settings shared by the root pom, `java-logging` and `java-testing` | none |
| [`java-logging`](java-logging/README.md) | Shared logging stack and `log4j2.xml` | none |
| [`java-testing`](java-testing/README.md) | Shared test dependencies, configuration and helpers | `tungnn.tutor.java.testing` |
| [`java-benchmark`](java-benchmark/README.md) | JMH benchmarks | `tungnn.tutor.java.benchmark` |
| `java-jls` | Java Language Specification samples | `tungnn.tutor.java.core.jls` |
| `java-lib` | Reusable utilities without third-party dependencies | `tungnn.tutor.java.core.lib` |
| `java-design-pattern` | GoF design pattern samples | unnamed package, see below |
| `java-sample` | Runnable language and platform samples | `tungnn.tutor.java.core.sample` |
| `java-algorithm` | Algorithms and data structures | `tungnn.tutor.java.core.algorithm` |
| `java-architecture` | Application architecture samples | `tungnn.tutor.java.core.architecture` |

The files of `java-design-pattern` are compact source files (a top-level `main` method), which belong to the unnamed package. The folders under `src/main/java/tungnn/tutor/java/core/designpattern` only group them: do not import them, run a file directly.

Where new code goes:

- Code other modules depend on belongs in `java-lib`.
- Demo programs with a `main` method belong in `java-sample` or one of the topic modules, never in `java-lib`.
- A module in `java-core` must not depend on `java-infra` or `tool-core`.
