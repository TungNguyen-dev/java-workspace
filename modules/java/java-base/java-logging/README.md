# java-logging

The logging stack of the workspace: the Log4j2 backend (`log4j-core`, `log4j-slf4j2-impl`) and the shared `log4j2.xml`. It contains no Java code. Adding it as a runtime dependency is enough to get working logging.

The root pom adds it as `optional`, so libraries do not pass it on. An executable Spring Boot module that inherits the root pom must redeclare it with `<optional>false</optional>`, otherwise the repackaged jar leaves it out.

## Configuration

All variables are optional. `LOG4J_*` are read by Log4j itself, `LOG_LLM_*` by the shared `log4j2.xml`.

| Variable | Default | Meaning |
| --- | --- | --- |
| `LOG4J_DEBUG` | off | Set to `true` to print the internal status messages of Log4j |
| `LOG4J_CONFIGURATION_FILE` | the shared `log4j2.xml` on the classpath | Another config file. Leave it unset rather than empty |
| `LOG_LLM_DIR` | `logs` | Folder of `llm-calls.log`. A relative path is resolved against the working directory. `logs/` is git-ignored. System property `log.llm.dir` takes precedence |
| `LOG_LLM_LEVEL` | `INFO` | Level of the LLM call logger; `OFF` disables it. `LOG_LEVEL` does not affect it. System property `log.llm.level` takes precedence |

## LLM call log

Events of logger `tungnn.tutor.java.ai.llm.calls` go to the console and to `llm-calls.log` (UTF-8, no ANSI colors). The file is created on the first event, so apps that never call an LLM create nothing.

The content includes full prompts and replies, and therefore any document sent to the model. Treat the console output and the files as sensitive.

The file rolls over to `llm-calls-<yyyy-MM-dd>-<i>.log.gz` when the day changes (on the first event of the new day) or when it reaches 50 MB. At each rollover only the 30 newest archives are kept. This is a count of files, not of days.

Processes that share one log directory write the same file and can lose or mix entries at rollover, so give each its own `LOG_LLM_DIR`.
