# tool-ai-usage-core

Report of usage, balance and cost of AI provider accounts. The providers live in [java-ai](../../../java/java-infra/java-composite/java-ai/README.md#provider-usage); this module turns their report into table rows and offers a command line app. It is also used by the Dev Desk plugin `plugin-ai-usage`. Root package: `tungnn.tutor.java.tool.aiusage`.

| Class | Content |
| --- | --- |
| `AiUsageApp` | Command line entry point |
| `AiUsageService` | Entry point for applications: parameters in, rows and summary out |
| `AiUsageArgsUtils` | Parses the provider and days parameters |
| `UsageRowUtils` | Flat table rows and the one-line summary |

## Run

```bash
mvn -pl modules/tool/tool-core/tool-ai-usage-core -am clean package -DskipTests
cp modules/tool/tool-core/tool-ai-usage-core/target/tool-ai-usage-core-0.0.1-SNAPSHOT-all.jar tools/bin/
tools/run-jar.sh tool-ai-usage-core-0.0.1-SNAPSHOT-all --days 30
```

| Option | Default | Meaning |
| --- | --- | --- |
| `--provider` | `all` | `all` or one provider id (`anthropic`, `deepseek`, `gemini`) |
| `--days` | `7` | Look-back window (balance is always current) |
| `--format` | `table` | `table` or `csv`; with `csv` the summary goes to stderr |

Exit code: `0` success, `1` at least one provider failed, `2` bad arguments. Credentials come from the environment, then from `llm.properties` in the working directory.
