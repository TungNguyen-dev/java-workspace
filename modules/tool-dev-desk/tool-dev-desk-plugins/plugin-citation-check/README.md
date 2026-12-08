# plugin-citation-check

Dev Desk plugin `citation-check`, using [tool-citation-check-core](../../../java-tool/tool-citation-check-core/README.md).

Upload a `.docx`, `.md` or `.txt` document at `/tools/citation-check` and get an `.xlsx` report. It lists every in-text citation (`[1]`, `[1, 3]`, `[2-4]`, `(Smith, 2020)`), compares them with the reference list, and, with `Verify online` on, looks each reference up in Crossref (DOI or search) or at its URL. Sheets: `Verify` (OK / NG / UNVERIFIED per citation), `Internal` (unknown, uncited, gaps, order, missing fields) and `Summary`. A page that blocks automated access is reported as UNVERIFIED, never guessed.

Set `CROSSREF_MAILTO` to send a contact address with the Crossref requests (optional). The same check runs from the command line with `tungnn.tutor.java.tool.citationcheck.CitationCheckApp <file> [--out report.xlsx] [--offline]`.
