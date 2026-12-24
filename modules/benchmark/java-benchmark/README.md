# java-benchmark

JMH benchmarks of workspace code. Root package: `tungnn.tutor.java.benchmark`.

To measure a module, add it as a dependency in `pom.xml`. Allowed: `tool`, `composite`, `component` and `base` modules (checked by `LayerRulesTest`).

| Class | Content |
| --- | --- |
| `JMH_01_HelloWorld` | Minimal JMH benchmark with its own `main` runner |

## Run

Run `JMH_01_HelloWorld` from the IDE, or build the shaded jar with `mvn -pl modules/benchmark/java-benchmark -am clean package -DskipTests` and run it with `java -jar`.
