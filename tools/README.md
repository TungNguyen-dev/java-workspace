# tools

Scripts to run and package the executable jars of the workspace. All commands below run from the repo root.

| Path | Meaning |
| --- | --- |
| `run-jar.sh` | Loads the env file and runs a jar under `caffeinate` |
| `bin/` | Built jars, Dev Desk `plugins/` and `portable/` output |
| `package/` | `package-app.sh` / `package-app.ps1`, launchers and presets in `profiles/` |
| `scripts/` | Single-file Java helpers, run with `java tools/scripts/<File>.java` |

## run-jar.sh

```bash
tools/run-jar.sh [-l] <jar-name[.jar]|path/to/file.jar> [args...]
```

`tools/run-jar.sh` loads `dev.env` (override with `ENV_FILE=path/to/env`), then runs `java -jar` under `caffeinate`. Jar lookup: a file path, then `tools/bin/<name>`, then `tools/bin/<name>.jar` (`BIN_DIR` overrides the folder). `-l` lists the jars in `tools/bin`. `DYLD_LIBRARY_PATH` is unset because it crashes Chrome spawned by ChromeDriver on macOS.

## Run dev-desk

```bash
mvn -pl modules/tool-dev-desk/tool-dev-desk-app,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-ai-usage,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-base64,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-citation-check,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-crawler,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-document-converter,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-doc-trans,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-llm-chat,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-price-compare,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-tcm-book-trans,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-text-correction -am clean package -DskipTests
cp modules/tool-dev-desk/tool-dev-desk-app/target/tool-dev-desk-app-1.0-SNAPSHOT.jar tools/bin/
mkdir -p tools/bin/plugins
cp modules/tool-dev-desk/dist/plugins/*.zip tools/bin/plugins/
tools/run-jar.sh tool-dev-desk-app-1.0-SNAPSHOT
```

`DEV_DESK_PLUGINS_DIR` and `DEV_DESK_DATA_DIR` in `dev.env` must be absolute paths to `tools/bin/plugins` and `modules/tool-dev-desk/dist/data`; relative paths resolve against the working directory. Each plugin build writes its zip to `modules/tool-dev-desk/dist/plugins`, so re-run the `cp` step after rebuilding a plugin; with `DEV_DESK_WATCH=true` the app hot-reloads the new zip.

The `DEV_DESK_*` variables and their defaults are listed in [tool-dev-desk-app](../modules/tool-dev-desk/tool-dev-desk-app/README.md#configuration).

Open http://127.0.0.1:8080 after startup. Pipelines, plugins and their settings: [modules/tool-dev-desk/README.md](../modules/tool-dev-desk/README.md).

## Run tool-doc-trans-tcm-core

```bash
mvn -pl modules/tool-core/tool-doc-trans-tcm-core -am clean package -DskipTests

cp modules/tool-core/tool-doc-trans-tcm-core/target/tool-doc-trans-tcm-core-0.0.1-SNAPSHOT-all.jar tools/bin/

tools/run-jar.sh tool-doc-trans-tcm-core-0.0.1-SNAPSHOT-all "<path/file.docx>"
```

Use the `-all` jar (the shaded executable one). `caffeinate` keeps the Mac awake during a long run. The result goes to `<out>/<yyyyMMdd_HHmmss>/` (next to the input file without `--out`).

| Option | Default | Meaning |
| --- | --- | --- |
| `--lang` | `VI` | Target language code (`VI`, `EN`, `JA`, `ZH`, ...) |
| `--out` | folder of the input file | Directory that holds the run folders |
| `--steps` | all steps | Comma separated: `correct-text,rebuild-structure,translate,refine-translation,format-formulas,export-docx` |
| `--no-refine` | refine on | Removes `rebuild-structure`, `refine-translation` and `format-formulas` |

| Variable | Default | Meaning |
| --- | --- | --- |
| `DEV_DESK_DEFAULT_PROVIDER`, `DEV_DESK_DEFAULT_MODEL` | none (required) | LLM provider and model, e.g. `deepseek` and `deepseek-v4-flash`; optional `DEV_DESK_DEFAULT_EFFORT`, `DEV_DESK_DEFAULT_TEMPERATURE` |
| Provider key, e.g. `DEEPSEEK_API_KEY` | none | API key; required even for `--steps export` |

Details of each step: [modules/tool-core/tool-doc-trans-tcm-core/README.md](../modules/tool-core/tool-doc-trans-tcm-core/README.md).

## Other executable jars

| Module | Build | Run | Details |
| --- | --- | --- | --- |
| `tool-todo-core` | `mvn -pl modules/tool-core/tool-todo-core -am clean package -DskipTests` | `tools/run-jar.sh tool-todo-core-<version>-all list` | [README](../modules/tool-core/tool-todo-core/README.md) |
| `tool-ai-usage-core` | `mvn -pl modules/tool-core/tool-ai-usage-core -am clean package -DskipTests` | `tools/run-jar.sh tool-ai-usage-core-<version>-all --days 7` | [README](../modules/tool-core/tool-ai-usage-core/README.md) |
| `tool-ai-history-core` | `mvn -pl modules/tool-core/tool-ai-history-core -am clean package -DskipTests` | `tools/run-jar.sh tool-ai-history-core-<version>-all --date <yyyy-MM-dd>` | [README](../modules/tool-core/tool-ai-history-core/README.md) |
| `tool-price-compare-core` | `mvn -pl modules/tool-core/tool-price-compare-core -am clean package -DskipTests` | `tools/run-jar.sh tool-price-compare-core-<version>-all "iPhone 16 Pro 256GB" --provider <provider> --model <model>` | [README](../modules/tool-core/tool-price-compare-core/README.md) |
| `tool-finance-sync-core` | `mvn -pl modules/tool-core/tool-finance-sync-core -am clean package -DskipTests` | `tools/run-jar.sh tool-finance-sync-core-<version>-all sync --config <file>` | [README](../modules/tool-core/tool-finance-sync-core/README.md) |

Copy the built jar from the module's `target/` to `tools/bin/` first, as in the sections above.

## Build portable app

`tools/package/package-app.sh` (macOS/Linux) and `tools/package/package-app.ps1` (Windows) turn an executable jar into a folder that runs without an installed JDK. They need JDK 25 with `jpackage` and `jdeps` on `PATH`. jpackage only builds for the OS and CPU it runs on, so build on each target OS.

```bash
# Preset (build modules first with --build)
tools/package/package-app.sh --profile dev-desk --build
tools/package/package-app.sh --profile tcm-book-trans

# Any executable jar (Spring Boot fat jar or shaded -all jar)
tools/package/package-app.sh --jar crawler-tool-app-0.0.1-SNAPSHOT.jar
```

```powershell
tools\package\package-app.ps1 -Profile dev-desk -Build
```

Output goes to `tools/bin/portable/<Name>-<mac|linux|win>/`:

| Path | Meaning |
| --- | --- |
| `<Name>.app` or `<Name>/` | jpackage app image with the bundled runtime |
| `run.sh` / `run.cmd` | Launcher: `cd` to its folder, loads `app.env`, starts the app |
| `app.env` | Copy of `.env.example`, edit it before running; never copy `dev.env` |
| `plugins/` | Dev Desk plugin zips (profile `dev-desk`) |

| Option | Meaning |
| --- | --- |
| `--profile <name>` | Preset from `tools/package/profiles/<name>.conf`; CLI options override it |
| `--jar <path\|name>` | Jar path, or a name looked up in `tools/bin` |
| `--build` | Run `mvn package` for the profile's modules first |
| `--name`, `--app-version` | App name and numeric version (default from the jar name; a leading `0` becomes `1`) |
| `--add-modules`, `--java-options` | Extra JDK modules and JVM options |
| `--extra <src[:dest]>`, `--deps-from <glob>` | Files copied next to the app; extra jars/zips scanned for needed JDK modules |
| `--env-default K=V`, `--env-template` | Override a key in `app.env`; use another template |
| `--console` | Windows console launcher (for CLI tools) |
| `--keep-work` | Keep the temp work dir for debugging |

Keep editable files (`app.env`, `plugins/`, data) outside the app bundle so macOS signatures stay valid. Run the launcher, not the `.app` directly, so the env is loaded.

## scripts

| File | Meaning |
| --- | --- |
| `scripts/ProjectPacker.java` | `merge <sourceDir> <outputFile>` packs a project into one file; `split <inputFile> <outputDir>` restores it |
| `scripts/ProjectContextGenerator.java` | `<projectDir>` writes a source-context dump under `storage/source-context` |
| `scripts/CollectUrl.java` | `<dir>` extracts the URLs found in the `.md` files of a directory |
