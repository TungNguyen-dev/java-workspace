# tool-dev-desk-core

Plugin runtime of Dev Desk. Root package: `tungnn.tutor.java.tool.hub.core`.

| Class | Content |
| --- | --- |
| `PluginService`, `IsolatedPluginClassLoader` | Loads each plugin zip in its own class loader |
| `PluginWatcher` | Hot reload of plugin zips |
| `ToolRegistry`, `ToolEntry` | The tools exposed by the loaded plugins |
| `DefaultToolContext` | The `ToolContext` handed to tools |
| `job.*` | `JobService`, `Job`, `JobStatus`, `JobTask`, `JobToolContext`: runs tools in the background; `JobHistory` is the port the host implements to keep run history |
| `view.*` | `FieldViewFactory`, `FieldView`, `Widget`, `ResultViewFactory`, `ResultView`: form fields and result views |
| `pipeline.*` | `PipelineLoader`, `PipelineDefinition`, `PipelineStep`, `PipelineService`, `PipelineTool` (see [pipelines](../README.md#tool-pipelines)) |
