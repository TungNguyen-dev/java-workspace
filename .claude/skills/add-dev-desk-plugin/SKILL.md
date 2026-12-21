---
name: add-dev-desk-plugin
description: Add a new plugin to the Dev Desk web UI. Use when asked to create a Dev Desk plugin or tool extension.
---

1. Read `docs/guides/add-dev-desk-plugin.md` and follow its steps, copying from `plugin-base64`.
2. Build: `mvn -f modules/tool/tool-dev-desk/pom.xml -pl tool-dev-desk-plugins/plugin-<name> -am clean package -DskipTests`.
3. Confirm the zip exists in `modules/tool/tool-dev-desk/dist/plugins`.
4. Update the Plugins table in `modules/tool/tool-dev-desk/README.md` and add a plugin README.
5. Run the `check-docs` skill.
