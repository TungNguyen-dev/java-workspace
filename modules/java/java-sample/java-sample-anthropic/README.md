# java-sample-anthropic

Claude API samples on the official SDK `com.anthropic:anthropic-java`, written to study for the Claude Certified Developer - Foundations (CCDV-F) exam. Root package: `tungnn.tutor.java.sample.anthropic`. The explanations live in [notes](notes/); each note names the samples that show its topics.

## Running

> **Running a `main` method calls the real Claude API and costs money, except `ApiKeySample` and `McpStdioServerSample`, which stay offline.** The batch sample submits several requests and can wait up to an hour; higher effort levels use more output tokens.

Set `ANTHROPIC_API_KEY`, and `ANTHROPIC_BASE_URL` only to reach another endpoint. From an IDE, run the `main` method. From the command line:

```bash
mvn -pl modules/java/java-sample/java-sample-anthropic -am install
mvn -pl modules/java/java-sample/java-sample-anthropic dependency:build-classpath -Dmdep.outputFile=target/classpath.txt
cd modules/java/java-sample/java-sample-anthropic
java -cp "target/classes:$(cat target/classpath.txt)" tungnn.tutor.java.sample.anthropic.messages.BasicMessageSample
```

The default model is `claude-opus-5-6`. It requires 30-day data retention unless your organization is eligible for zero data retention.

## Tests

The tests run offline against a local stub server and need no API key:

```bash
mvn -pl modules/java/java-sample/java-sample-anthropic -am test
```

## Exam domains

> **The blueprint below has not been checked against the official exam guide.** The domains and weights of version 1.1 come from the third-party sites <https://claude.termidy.com/ccdv-f/> and <https://aicertguides.com/ccdv-f>. Confirm them with the official guide before planning your study around them.

| Domain | Weight | Note |
| --- | --- | --- |
| Agents and Workflows | 17% | [01-agents-workflows](notes/01-agents-workflows.md) |
| Applications and Integration | 20% | [02-applications-integration](notes/02-applications-integration.md) |
| Claude Code | 8% | [03-claude-code](notes/03-claude-code.md) |
| Eval, Testing and Debugging | 10% | [04-eval-testing](notes/04-eval-testing.md) |
| Model Selection and Optimization | 12% | [05-model-selection](notes/05-model-selection.md) |
| Prompt and Context Engineering | 15% | [06-prompt-context](notes/06-prompt-context.md) |
| Security and Safety | 8% | [07-security-safety](notes/07-security-safety.md) |
| Tools and MCPs | 10% | [08-tools-mcp](notes/08-tools-mcp.md) |

All eight domains have notes; domain 3 (Claude Code) has example files instead of Java samples.
