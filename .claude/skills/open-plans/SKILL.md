---
name: open-plans
description: List the plans in docs/plans that are still open (Draft or Active), with what is left to do on each. Use when asked which plans are open, unfinished, pending or in progress ("plan nào đang mở", "còn plan nào chưa xong").
---

Run from the repository root:

- `.claude/skills/open-plans/plans.sh`: open plans on `origin/master`, plus every plan this checkout has changed but not merged.
- `--all`: also list `Done` and `Superseded` plans on `origin/master`.
- `--clones`: also read unmerged plan changes from sibling clones of this repository. Use only when the session coordinates several clones or the user asks.

A row from a checkout is newer than the `origin/master` row for the same plan, so report its status and say it is not merged. A squash-merged branch that is still checked out also shows up this way; check the pull request before calling it unmerged.

For each open plan, say what is left:

1. Read its row in `docs/plans/README.md`, then the `Các bước`, `Kết quả` and `Comment` parts of the plan.
2. Check claims about pull requests with `gh pr list --state all --json number,state,headRefName,baseRefName`. Index notes can be stale.

Answer in the user's language with a table of plan, status and remaining work. Mention stale notes and the script's warnings. This skill is read-only: do not edit plans or the index unless asked.
