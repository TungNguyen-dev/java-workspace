# java-workspace

## Run dev-desk

```bash
mvn -pl modules/tool-dev-desk/tool-dev-desk-app,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-base64,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-citation-check,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-crawler,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-document-converter,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-docs-trans,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-med-doc-trans,modules/tool-dev-desk/tool-dev-desk-plugins/plugin-text-correction -am clean package -DskipTests
cp modules/tool-dev-desk/tool-dev-desk-app/target/tool-dev-desk-app-1.0-SNAPSHOT.jar tools/bin/
mkdir -p tools/bin/plugins
cp modules/tool-dev-desk/dist/plugins/*.zip tools/bin/plugins/

tools/run-jar.sh tool-dev-desk-app-1.0-SNAPSHOT
```

`tools/run-jar.sh` loads `dev.env` (override with `ENV_FILE=path/to/env`), then runs `java -jar` under `caffeinate`. Jar lookup: a file path, then `tools/bin/<name>`, then `tools/bin/<name>.jar`.

Run from the repo root. `DEV_DESK_PLUGINS_DIR` and `DEV_DESK_DATA_DIR` in `dev.env` must be absolute paths to `tools/bin/plugins` and `modules/tool-dev-desk/dist/data`; relative paths resolve against the working directory. Each plugin build writes its zip to `modules/tool-dev-desk/dist/plugins`, so re-run the `cp` step after rebuilding a plugin; with `DEV_DESK_WATCH=true` the app hot-reloads the new zip.

| Variable | Default | Meaning |
| --- | --- | --- |
| `DEV_DESK_PORT` | `8080` | HTTP port |
| `DEV_DESK_BIND_ADDRESS` | `127.0.0.1` | Bind address |
| `DEV_DESK_PLUGINS_DIR` | `plugins` | Plugin directory |
| `DEV_DESK_DATA_DIR` | `data` | Data directory |
| `DEV_DESK_WATCH` | `true` | Hot-reload plugins |
| `DEV_DESK_ALLOWED_PLUGINS` | empty (all) | Comma-separated plugin ids allowed to load, e.g. `base64,docs-trans` |
| `DEV_DESK_USERNAME` / `DEV_DESK_PASSWORD` | `admin` / empty | Login credentials |

Open http://127.0.0.1:8080 after startup.

## Tool pipelines (Dev Desk)

A pipeline chains tools: the file returned by a step becomes the input file of the next one. Each `*.json` file in `<DEV_DESK_DATA_DIR>/pipelines/` shows up as the tool `pipeline-<id>`, with the parameters of every step on one form. With `DEV_DESK_WATCH=true` changed files are reloaded.

```bash
mkdir -p modules/tool-dev-desk/dist/data/pipelines
cp modules/tool-dev-desk/pipelines/*.json modules/tool-dev-desk/dist/data/pipelines/
```

| Field | Meaning |
| --- | --- |
| `id`, `name`, `description`, `category` | How the pipeline is listed; only `id` is required |
| `steps[].toolId` | Tool to run; its plugin must be loaded |
| `steps[].label` | Name shown on the form and in the result |
| `steps[].params` | Default parameter values, as strings. An option must match exactly, a boolean is `true` or `false` |
| `steps[].inputParam` | Parameter that receives the previous file, default `file` |

The sample `med-doc-zh-vi` needs the `document-converter` and `med-doc-trans` plugins. The translator corrects OCR errors in its own `text-correct` step and reads `.docx` itself, so the first step is only there to show how steps are chained. A copy of the earlier sample in the data directory still sets `step-fix-ocr` and is rejected: copy the file again.

## Citation Checker (Dev Desk plugin)

Upload a `.docx`, `.md` or `.txt` document at `/tools/citation-check` and get an `.xlsx` report. It lists every in-text citation (`[1]`, `[1, 3]`, `[2-4]`, `(Smith, 2020)`), compares them with the reference list, and, with `Verify online` on, looks each reference up in Crossref (DOI or search) or at its URL. Sheets: `Verify` (OK / NG / UNVERIFIED per citation), `Internal` (unknown, uncited, gaps, order, missing fields) and `Summary`. A page that blocks automated access is reported as UNVERIFIED, never guessed.

Set `CROSSREF_MAILTO` to send a contact address with the Crossref requests (optional). The same check runs from the command line with `tungnn.tutor.java.tool.citation.CitationCheckApp <file> [--out report.xlsx] [--offline]`.

## Web Crawler (Dev Desk plugin)

Crawl pages at `/tools/web-crawl`: one URL per line, 1-4 browsers, optional headless. One page returns a `.md` file; several return a zip of numbered `.md` files and the failed URLs are listed in the message. It uses the crawlers of `tool-crawler-core` and its own Chrome profiles (`crawler_N`), so it can run while Browser Setup holds `profile_N` windows. Chrome needs the same `WEBDRIVER_*` environment as Browser Setup.

## Browser Setup (Dev Desk plugin)

Start or stop empty ChromeDriver windows from the Dev Desk UI at `/tools/browser-setup`. Pick `start` or `stop` and press Run. `start` tiles the windows in a grid; Chrome also closes when the plugin is unloaded or Dev Desk exits.

```bash
mvn -f modules/tool-dev-desk/pom.xml clean package -DskipTests
```

The plugin zip is written to `modules/tool-dev-desk/dist/plugins/`.

| Variable | Default | Meaning |
| --- | --- | --- |
| `WEBDRIVER_POOL_PROFILE_PREFIX` | `profile_` | Profile name prefix |
| `WEBDRIVER_POOL_HEADLESS` | `false` | Run Chrome headless (no window tiling) |

## Run tool-med-doc-trans-core

```bash
mvn -pl modules/java-tool/tool-med-doc-trans-core -am clean package -DskipTests

cp modules/java-tool/tool-med-doc-trans-core/target/tool-med-doc-trans-core-0.0.1-SNAPSHOT-all.jar tools/bin/

tools/run-jar.sh tool-med-doc-trans-core-0.0.1-SNAPSHOT-all "<path/file.docx>"
```

Use the `-all` jar (the shaded executable one). Run from the repo root so relative paths resolve from there; `tools/run-jar.sh` loads `dev.env` the same way as above, and `caffeinate` keeps the Mac awake during a long run. The result goes to `<out>/<yyyyMMdd_HHmmss>/` (next to the input file without `--out`).

| Option | Default | Meaning |
| --- | --- | --- |
| `--lang` | `VI` | Target language code (`VI`, `EN`, `JA`, `ZH`, ...) |
| `--out` | folder of the input file | Directory that holds the run folders |
| `--steps` | all steps | Comma separated: `text-correct,structure-source,glossary,translate,polish-target,format-target,check-doses,export` |
| `--no-refine` | refine on | Removes `structure-source`, `polish-target` and `format-target` |

| Variable | Default | Meaning |
| --- | --- | --- |
| `DOCTRANS_TRANSLATOR_PROVIDER` | `deepseek` | LLM provider |
| Provider key, e.g. `DEEPSEEK_API_KEY` | none | API key; required even for `--steps export` |

Details of each step: `modules/java-tool/tool-med-doc-trans-core/README.md`.

## Build portable app

`tools/package/package-app.sh` (macOS/Linux) and `tools/package/package-app.ps1` (Windows) turn an executable jar into a folder that runs without an installed JDK. They need JDK 25 with `jpackage` and `jdeps` on `PATH`. jpackage only builds for the OS and CPU it runs on, so build on each target OS.

```bash
# Preset (build modules first with --build)
tools/package/package-app.sh --profile dev-desk --build
tools/package/package-app.sh --profile med-doc-trans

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
