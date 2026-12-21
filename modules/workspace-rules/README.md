# workspace-rules

Tests that keep the module layers in order. No production code and no internal dependencies.

`LayerRulesTest` checks every internal dependency, both the ones declared in a `pom.xml` and the ones used by an `import` in `src/main`, against the layer of each module in [layers.properties](src/test/resources/layers.properties). The rule and the layers are described in [docs/architecture/overview.md](../../docs/architecture/overview.md). A new module must be added to `layers.properties`.

```bash
mvn -pl modules/workspace-rules test
```
