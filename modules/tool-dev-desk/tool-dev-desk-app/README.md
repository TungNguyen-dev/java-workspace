# tool-dev-desk-app

Spring Boot web application (Spring MVC, Thymeleaf, Spring Security). Root package: `tungnn.tutor.java.tool.hub.app`; entry point `ToolHubApplication`.

| Package | Content |
| --- | --- |
| `ui` | Builds the form and result views from `ParamSpec` and `ToolLayout` |
| `web` | `ToolController`, `DownloadStore` |
| `job` | Runs tools in the background: `JobService`, `Job` |
| `run` | Run history in SQLite (`<DEV_DESK_DATA_DIR>/runs.db`, kept 30 days): `RunStore` |
| `config` | `HubProperties`, `SecurityConfig`, plugin and pipeline watchers |

## Configuration

| Variable | Default | Meaning |
| --- | --- | --- |
| `DEV_DESK_PORT` | `8080` | HTTP port |
| `DEV_DESK_BIND_ADDRESS` | `127.0.0.1` | Bind address |
| `DEV_DESK_PLUGINS_DIR` | `plugins` | Plugin directory |
| `DEV_DESK_DATA_DIR` | `data` | Data directory |
| `DEV_DESK_WATCH` | `true` | Hot-reload plugins |
| `DEV_DESK_ALLOWED_PLUGINS` | empty (all) | Comma-separated plugin ids allowed to load |
| `DEV_DESK_SHOW_EXPERIMENTAL` | `false` | Show tools marked `@Experimental` |
| `DEV_DESK_USERNAME` / `DEV_DESK_PASSWORD` | `admin` / empty | Login credentials |

## Run

Build, copy the plugins and start: [tools/README.md](../../../tools/README.md#run-dev-desk).
