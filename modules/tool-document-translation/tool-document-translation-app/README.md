# tool-document-translation-app

Spring Boot REST application that translates documents as background jobs. Root package: `tungnn.tutor.java.spring.tool.doctrans.app`; entry point `DocumentTranslationToolApplication`.

| Endpoint | Meaning |
| --- | --- |
| `POST /api/v1/translation-jobs` | Upload a document (multipart, up to 50 MB) and start a job |
| `GET /api/v1/translation-jobs/{jobId}` | Job status |
| `GET /api/v1/translation-jobs/{jobId}/download` | Download the translated document |

Jobs are kept in memory and run on a small worker pool; files go under `storage/app/doctrans`.

## Configuration

Port `8080`. `DOCTRANS_TRANSLATOR_PROVIDER` selects the provider (`dummy`, `gemini`, `huggingface`, `ollama`, `ollama-openai`, `deepseek`) and each provider has its own `*_API_KEY` / `*_MODEL` / `*_BASE_URL` variables (see `dev.env` and `application.yaml`). `LOG_LEVEL_DOCTRANS` sets the log level.

`DOCTRANS_PROMPT_DIR` (directory whose `.md`/`.txt` files are added to the system prompt in file name order) and `DOCTRANS_PROMPT` (inline text) add translation instructions, for example [docs/prompts/doctrans-dongy](../../../docs/prompts/doctrans-dongy/dongy.md). A relative directory is resolved against the working directory. The translation memory is keyed by target language and source text only, so changing the instructions does not retranslate cached segments.

## Run

Build and run: [tools/README.md](../../../tools/README.md).
