# tool-citation-check-core

Checks the citations of a document against its reference list and the online sources. Root package: `tungnn.tutor.java.tool.citationcheck`.

Input is a `.docx`, `.md` or `.txt` document; output is an `.xlsx` report. It lists every in-text citation (`[1]`, `[1, 3]`, `[2-4]`, `(Smith, 2020)`), compares them with the reference list, and, with online verification on, looks each reference up in Crossref (DOI or search) or at its URL. Sheets: `Verify` (OK / NG / UNVERIFIED per citation), `Internal` (unknown, uncited, gaps, order, missing fields) and `Summary`. A page that blocks automated access is reported as UNVERIFIED, never guessed.

| Package | Content |
| --- | --- |
| `reference` | `InTextCitationUtils`, `ReferenceListUtils`, `DoiUtils` |
| `check` | `ConsistencyCheckUtils`: internal consistency |
| `verify` | `SourceVerifier`, `HttpFetcher`, `MetadataMatchUtils` |
| `report` | `CitationReportXlsxUtils` |

## Run

```bash
java -cp tool-citation-check-core.jar tungnn.tutor.java.tool.citationcheck.CitationCheckApp <file> [--out report.xlsx] [--offline]
```

## Configuration

`CROSSREF_MAILTO` sends a contact address with the Crossref requests (optional).

Used by the Dev Desk plugin [plugin-citation-check](../../tool-dev-desk/tool-dev-desk-plugins/plugin-citation-check/README.md).
