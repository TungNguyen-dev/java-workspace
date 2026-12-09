---
paths:
  - "docs/**"
  - "**/README.md"
---

- Files in `docs/` are Vietnamese with identifiers, paths and technical terms kept as is; module READMEs are English.
- Every `docs/` file has the header line `> Trạng thái: Active | Draft | Superseded · Cập nhật: YYYY-MM-DD · Module: ...` under the title.
- Start new files from `docs/templates/`.
- Describe each fact in one owning file and link to it elsewhere; see [docs/README.md](../../docs/README.md).
- After editing, run the `check-docs` skill.
