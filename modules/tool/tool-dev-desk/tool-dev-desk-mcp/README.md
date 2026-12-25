# tool-dev-desk-mcp

MCP server bridge of Dev Desk. Root package: `tungnn.tutor.java.tool.hub.mcp`.

| Class | Content |
| --- | --- |
| `McpToolBridge` | Publishes every tool of the `ToolRegistry` as an MCP tool, runs calls as jobs and adds the `dev-desk-job` tool |
| `McpSchemaUtils`, `McpInputBinder` | Input schema of a tool and binding of the call arguments |
| `McpResultMapper`, `McpOutputStore` | Maps a job to a call result and writes result files to disk |
| `McpOriginFilter` | Rejects requests whose `Origin` is not loopback |

The module holds no Spring Boot configuration: [tool-dev-desk-app](../tool-dev-desk-app/README.md#mcp-server) brings the MCP server starter, creates the beans and serves `/mcp`. Design (Vietnamese): [docs/subsystems/dev-desk.md](../../../../docs/subsystems/dev-desk.md#mcp-server).
