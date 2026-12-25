# tool-dev-desk

- A plugin depends only on `tool-dev-desk-api` (scope `provided`) and modules of `tool-core`, never on `tool-dev-desk-core` or `java-infra` (`workspace-rules` tests this).
- Module `plugin-<name>` has `plugin.id` `<name>`.
- Each plugin build writes its zip to `modules/tool/tool-dev-desk/dist/plugins`; copy it to `tools/bin/plugins` again after every rebuild. With `DEV_DESK_WATCH=true` the app hot-reloads it.
- Spring AI and Jackson versions are declared here in `pom.xml` and again in `modules/java/java-infra/pom.xml`; change both when upgrading.
- The MCP SDK is not managed by the imported BOMs: bump `mcp-sdk.version` in `pom.xml` together with `spring-ai.version`.

Details: [docs/subsystems/dev-desk.md](../../../docs/subsystems/dev-desk.md), [docs/guides/add-dev-desk-plugin.md](../../../docs/guides/add-dev-desk-plugin.md).
