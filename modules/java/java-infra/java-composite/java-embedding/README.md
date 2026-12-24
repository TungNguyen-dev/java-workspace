# java-embedding

Embedding, vector search and RAG on Spring AI (no auto-configuration). Embeddings come from Ollama, vectors live in Chroma.

## Run locally

```bash
docker compose -f modules/java/java-infra/java-composite/java-embedding/docker-compose.yml up -d
ollama pull nomic-embed-text
set -a; source dev.env; set +a
```

## CLI

`tungnn.tutor.java.embedding.cli.EmbeddingCli`

```bash
ingest docs/subsystems
search "how are documents translated" --top-k 5
ask "how are documents translated" --provider ollama --model qwen3-4b
```

## Tests

`mvn -pl modules/java/java-infra/java-composite/java-embedding test` runs offline with a fake embedding model and `SimpleVectorStore`.
`EMBEDDING_LIVE_TEST=true mvn -pl modules/java/java-infra/java-composite/java-embedding test -Dtest=EmbeddingLiveIT` needs Chroma and Ollama running.
`mvn -pl modules/java/java-infra/java-composite/java-embedding verify -Dtest=EmbeddingContainersIT` starts Chroma and Ollama with Testcontainers (Docker required, pulls `nomic-embed-text` on first run).
