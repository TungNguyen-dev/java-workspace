# java-obsidian

Access to an Obsidian vault through the Obsidian CLI and the filesystem. Root package: `tungnn.tutor.java.obsidian`.

| Package | Content |
| --- | --- |
| `cli` | `ObsidianCli`, `CommandRunner`, `ProcessCommandRunner` |
| `note` | `NoteService`, `NoteDraft`, `Frontmatter` |
| `vault` | `VaultService` |
| `template` | `TemplateService` |
| `report` | `ReportService`, `IndexNoteGenerator`, link health and periodic reports |
| `config` | `ObsidianConfig` |

Entry points: `Obsidian`, `ObsidianUtils`, `ObsidianDemo`.

## Configuration

All variables are optional. It needs Obsidian 1.12.7+ with Settings > General > Command line interface enabled.

| Variable | Default | Meaning |
| --- | --- | --- |
| `OBSIDIAN_CLI_PATH` | `/usr/local/bin/obsidian` | CLI symlink, not `Obsidian.app/Contents/MacOS/obsidian` (the GUI binary) |
| `OBSIDIAN_VAULT` | the active vault | Vault name or id |
| `OBSIDIAN_TIMEOUT_SECONDS` | `60` | Timeout of one CLI call |
| `OBSIDIAN_TEMPLATES_FOLDER` | none (the folder set in Obsidian's Templates) | Templates folder |
| `OBSIDIAN_REPORTS_FOLDER` | `Reports` | Folder of the generated reports |
| `OBSIDIAN_AUTHOR` | none | Author of new notes |
