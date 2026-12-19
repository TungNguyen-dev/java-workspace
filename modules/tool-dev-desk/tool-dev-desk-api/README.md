# tool-dev-desk-api

The contract between Dev Desk and its plugins. Root package: `tungnn.tutor.java.tool.hub.api`.

Main types: `ToolResult`, `ToolContext`, `ParamSpec`, `ToolLayout`, `ToolFile`, `ToolException`, the `@Experimental` marker (hidden unless `DEV_DESK_SHOW_EXPERIMENTAL=true`) and `PluginClassLoaderUtils`. `ParamSpec.withOptionsBy` makes an `enum:` field depend on another field (used by `LlmParamUtils` for provider → model → effort). Plugins depend only on this module.
