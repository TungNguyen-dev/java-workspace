# java-sample

Runnable samples of the workspace libraries and of external SDKs. Nothing here is a dependency of another module.

| Module | Content | Root package |
| --- | --- | --- |
| [`java-sample-anthropic`](java-sample-anthropic/README.md) | Claude API samples and CCDV-F study notes, on the official SDK `com.anthropic:anthropic-java` (not `java-ai` or `java-claude`) | `tungnn.tutor.java.sample.anthropic` |
| [`java-sample-foundation`](java-sample-foundation/README.md) | Basic language and JDK samples, using `java-foundation` | `tungnn.tutor.java.core.sample` |

## Convention

One sample module per library: the samples of `java-<name>` live in `java-sample-<name>`.

## Layer

The modules here form the `sample` group: they may use `java-component`, `java-composite` and `java-base`, and no module may depend on them. A new module must be added to the [pom](pom.xml) and to [layers.properties](../../workspace-rules/src/test/resources/layers.properties), see [docs/architecture/overview.md](../../../docs/architecture/overview.md).
