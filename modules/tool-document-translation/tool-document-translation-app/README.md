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

## Run

Build and run: [tools/README.md](../../../tools/README.md).
