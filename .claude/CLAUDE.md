<!-- CODEGRAPH_START -->
## CodeGraph

In repositories indexed by CodeGraph (a `.codegraph/` directory exists at the repo root), reach for it BEFORE grep/find or reading files when you need to understand or locate code:

- **MCP tool** (when available): `codegraph_explore` answers most code questions in one call — the relevant symbols' verbatim source plus the call paths between them, including dynamic-dispatch hops grep can't follow. Name a file or symbol in the query to read its current line-numbered source. If it's listed but deferred, load it by name via tool search.
- **Shell** (always works): `codegraph explore "<symbol names or question>"` prints the same output.

If there is no `.codegraph/` directory, skip CodeGraph entirely — indexing is the user's decision.
<!-- CODEGRAPH_END -->

## Project

Multi-module Maven workspace on JDK 25, package root `tungnn.tutor.java.*`. Module list: [README.md](../README.md). Technical docs (Vietnamese): [docs/README.md](../docs/README.md).

## Commands

```bash
mvn clean install -DskipTests          # build everything
mvn -pl <module> -am test              # one module and its dependencies
mvn fmt:format                         # format before commit
mvn -B -ntp verify                     # full build with tests
```

Running jars and packaging: [tools/README.md](../tools/README.md).

## Read before doing

| Task | Read |
| --- | --- |
| Writing or naming code | [docs/guides/conventions.md](../docs/guides/conventions.md) |
| Writing or running tests | [docs/guides/testing.md](../docs/guides/testing.md) |
| Env vars and config | [docs/guides/configuration.md](../docs/guides/configuration.md) |
| Adding a Dev Desk plugin | [docs/guides/add-dev-desk-plugin.md](../docs/guides/add-dev-desk-plugin.md) |
| Adding an LLM or usage provider | [docs/guides/add-llm-provider.md](../docs/guides/add-llm-provider.md), [docs/guides/add-usage-provider.md](../docs/guides/add-usage-provider.md) |
| Module relationships | [docs/architecture/overview.md](../docs/architecture/overview.md) |

## Boundaries

- `storage/` and `.data/` hold personal tool input and output: do not read or modify them unless asked.
- Never read `dev.env`, other `*.env` files or `.aws/` (denied in settings); do not `cat` or `grep` them either. `.env.example` is fine.
- `target/`, `tools/bin/` and `modules/tool/tool-dev-desk/dist/` are build output.

## Keep docs in sync

- Renaming or deleting a class: fix every doc that mentions it.
- Adding a dependency between modules: update `docs/architecture/overview.md`.

## Git

Conventional Commits: `feat(ai): ...`, `build: ...`, `refactor(logging): ...`.

- Do not commit directly on `master`. For each task, create a new feature branch from an up-to-date `master` (e.g. `feat/<short-name>`, `fix/<short-name>`, `refactor/<short-name>`), commit there, then open a merge request (pull request on GitHub) into `master`.
- One task, one branch, one MR. You may push the branch, open the MR, merge it into `master` and do the follow-up steps (retarget, rebase, delete the merged branch) without asking.
- Never force push to `master`.
