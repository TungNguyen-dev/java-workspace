# java-embedding

Embedding, vector search and RAG on Spring AI (no auto-configuration). Embeddings come from Ollama, vectors live in Chroma.

## Run locally

```bash
docker compose -f modules/java/java-infra/java-composite/java-embedding/docker-compose.yml up -d
ollama pull nomic-embed-text
set -a; source dev.env; set +a
```

## Configuration

All variables are optional. The embedding model is only a model name, not an LLM spec.

| Variable | Default | Meaning |
| --- | --- | --- |
| `EMBEDDING_PROVIDER` | `ollama` | Only `ollama` is supported |
| `EMBEDDING_MODEL` | `nomic-embed-text` | Embedding model |
| `EMBEDDING_BASE_URL` | `OLLAMA_NATIVE_BASE_URL`, then `http://localhost:11434` | Embedding endpoint |
| `EMBEDDING_DIMENSIONS` | not set | Vector size |
| `VECTOR_STORE_TYPE` | `chroma` | Only `chroma` is supported |
| `CHROMA_BASE_URL` | `http://localhost:8001` | Chroma server; 8001 because 8000 is the default of the `vllm` provider |
| `CHROMA_TENANT` | `default_tenant` | Chroma tenant |
| `CHROMA_DATABASE` | `default_database` | Chroma database |
| `CHROMA_COLLECTION` | `java-embedding` | Chroma collection |
| `EMBEDDING_LIVE_TEST` | `false` | `true` enables `EmbeddingLiveIT` |

## CLI

`tungnn.tutor.java.embedding.cli.EmbeddingCli`

```bash
ingest docs/subsystems
search "how are documents translated" --top-k 5
ask "how are documents translated" --provider ollama --model qwen3-4b
```

`search` takes `--top-k`; `ask` also takes `--provider`, `--model`, `--effort` and `--temperature`; `ingest` takes no option. An unknown option is an error (exit 2). Put `--` before a query that starts with `-`.

## Tests

`mvn -pl modules/java/java-infra/java-composite/java-embedding test` runs offline with a fake embedding model and `SimpleVectorStore`.
`EMBEDDING_LIVE_TEST=true mvn -pl modules/java/java-infra/java-composite/java-embedding test -Dtest=EmbeddingLiveIT` needs Chroma and Ollama running.
`mvn -pl modules/java/java-infra/java-composite/java-embedding verify -Dtest=EmbeddingContainersIT` starts Chroma and Ollama with Testcontainers (Docker required, pulls `nomic-embed-text` on first run).
