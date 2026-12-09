---
name: check-docs
description: Verify docs and READMEs that were edited. Use after changing anything under docs/ or a README.
---

Run the two checks from `docs/README.md` on the changed files (`git diff --name-only` plus untracked):

1. Every relative link resolves (`test -e` on the target path, ignoring the `#anchor`).
2. Every class or path named in backticks exists (`git grep -l "class Name"`, `test -e path`).

Report a list of broken links and missing names, with file and line. Fix them only if asked.
