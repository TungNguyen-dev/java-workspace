# plugin-browser-setup

Dev Desk plugin `browser-setup`, using `java-selenium`.

Start or stop empty ChromeDriver windows from the Dev Desk UI at `/tools/browser-setup`. Pick `start` or `stop` and press Run. `start` tiles the windows in a grid; Chrome also closes when the plugin is unloaded or Dev Desk exits.

```bash
mvn -f modules/tool-dev-desk/pom.xml clean package -DskipTests
```

The plugin zip is written to `modules/tool-dev-desk/dist/plugins/`.

| Variable | Default | Meaning |
| --- | --- | --- |
| `WEBDRIVER_POOL_PROFILE_PREFIX` | `profile_` | Profile name prefix |
| `WEBDRIVER_POOL_HEADLESS` | `false` | Run Chrome headless (no window tiling) |
