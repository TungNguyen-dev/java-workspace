# workspace-rules

Tests that keep the module layers in order. No production code and no internal dependencies.

`LayerRulesTest` checks every internal dependency, both the ones declared in a `pom.xml` and the ones used by an `import` in `src/main`, against the layer of each module, and that each module sits in the folder of its group (`modules/java/java-base`, `modules/java/java-infra/java-component`, `modules/java/java-infra/java-composite`, `modules/java/java-sample`, `modules/tool`, `modules/spring`, `modules/benchmark/java-benchmark`). The layers are in [layers.properties](src/test/resources/layers.properties). The rule is described in [docs/architecture/overview.md](../../docs/architecture/overview.md). A new module must be added to `layers.properties`. It also checks that no module of `modules/tool/tool-core` depends on `java-claude` directly: the Claude CLI is reached through `java-ai`.

```bash
mvn -pl modules/workspace-rules test
```
