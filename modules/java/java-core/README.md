# java-core

Plain Java for demos, samples and the Java Language Specification. Nothing here is a dependency of another module.

| Module | Content | Root package |
| --- | --- | --- |
| `java-jls` | Java Language Specification samples | `tungnn.tutor.java.core.jls` |
| `java-design-pattern` | GoF design pattern samples | unnamed package, see below |
| `java-sample` | Basic language and JDK samples (strings, regex, collections, streams, time, I/O, concurrency, networking, shared memory, JDBC) | `tungnn.tutor.java.core.sample` |
| `java-algorithm` | Algorithms and data structures | `tungnn.tutor.java.core.algorithm` |
| `java-architecture` | Application architecture samples | `tungnn.tutor.java.core.architecture` |

The files of `java-design-pattern` are compact source files (a top-level `main` method), which belong to the unnamed package. The folders under `src/main/java/tungnn/tutor/java/core/designpattern` only group them: do not import them, run a file directly.

Where new code goes:

- Demo programs with a `main` method belong in `java-sample` or one of the topic modules, never in `java-foundation`.
- Code other modules depend on belongs in [`java-base`](../java-base/README.md).
- A module in `java-core` may use `java-base` only, never `java-infra` or `tool-core`.
