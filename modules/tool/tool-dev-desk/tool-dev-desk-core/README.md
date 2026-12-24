# tool-dev-desk-core

Plugin runtime of Dev Desk. Root package: `tungnn.tutor.java.tool.hub.core`.

| Class | Content |
| --- | --- |
| `PluginService`, `IsolatedPluginClassLoader` | Loads each plugin zip in its own class loader |
| `PluginWatcher` | Hot reload of plugin zips |
| `ToolRegistry`, `ToolEntry` | The tools exposed by the loaded plugins |
| `DefaultToolContext` | The `ToolContext` handed to tools |
| `pipeline.*` | `PipelineLoader`, `PipelineDefinition`, `PipelineStep`, `PipelineService`, `PipelineTool` (see [pipelines](../README.md#tool-pipelines)) |
