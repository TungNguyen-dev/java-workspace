# tool-dev-desk-app

Spring Boot web application (Spring MVC, Thymeleaf, Spring Security). Root package: `tungnn.tutor.java.tool.hub.app`; entry point `ToolHubApplication`.

| Package | Content |
| --- | --- |
| `ui` | Page layout and form binding: `ToolCatalog`, `ToolView`, `LayoutResolver`, `ParamBinder`; field and result views come from `hub.core.view` in [tool-dev-desk-core](../tool-dev-desk-core/README.md) |
| `web` | `ToolController`, `DownloadStore` |
| `run` | Run history in SQLite (`<DEV_DESK_DATA_DIR>/runs.db`, kept 30 days): `RunStore` |
| `config` | `HubProperties`, `SecurityConfig`, `JobConfig` (beans for the job and result view classes of [tool-dev-desk-core](../tool-dev-desk-core/README.md)), `McpConfig` (beans for the MCP server bridge of [tool-dev-desk-mcp](../tool-dev-desk-mcp/README.md)), plugin and pipeline watchers |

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
| `DEV_DESK_MCP_ENABLED` | `true` | Serve the MCP endpoint `/mcp` |
| `DEV_DESK_DEFAULT_PROVIDER`, `DEV_DESK_DEFAULT_MODEL` | none | Default LLM of the forms |
| `DEV_DESK_DEFAULT_EFFORT`, `DEV_DESK_DEFAULT_TEMPERATURE` | none | Optional settings of that LLM |

## MCP server

Every tool in the registry, including pipelines, is exposed over MCP (Streamable HTTP) at `http://127.0.0.1:8080/mcp`; plugins loaded, removed or hot-reloaded update the tool list. Design: [docs/subsystems/dev-desk.md](../../../../docs/subsystems/dev-desk.md#mcp-server).

```bash
claude mcp add --transport http dev-desk http://127.0.0.1:8080/mcp
```

- File parameters take absolute local paths (`folder` takes a directory); a file result is written to `<DEV_DESK_DATA_DIR>/mcp-output/<id>/` and its path is returned. Outputs older than one day are removed.
- A call waits up to 45 s. A longer run returns a job id: call `dev-desk-job` with `jobId` and `action` `status` (wait again), `continue` (release a tool waiting for you, such as the crawler's login pause) or `cancel`.
- With `DEV_DESK_PASSWORD` set, `/mcp` needs HTTP Basic credentials. Requests whose `Origin` is not loopback are rejected.

## Run

Build, copy the plugins and start: [tools/README.md](../../../../tools/README.md#run-dev-desk).
