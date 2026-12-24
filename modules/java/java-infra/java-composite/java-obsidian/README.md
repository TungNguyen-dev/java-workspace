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

`OBSIDIAN_CLI_PATH`, `OBSIDIAN_VAULT`, `OBSIDIAN_TIMEOUT_SECONDS`, `OBSIDIAN_TEMPLATES_FOLDER`, `OBSIDIAN_REPORTS_FOLDER`, `OBSIDIAN_AUTHOR` (see `dev.env`).
