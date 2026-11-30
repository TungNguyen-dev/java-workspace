# java-embedding

Embedding, vector search and RAG on Spring AI (no auto-configuration). Embeddings come from Ollama, vectors live in Chroma.

## Run locally

```bash
docker compose -f modules/java-infra/java-embedding/docker-compose.yml up -d
ollama pull nomic-embed-text
set -a; source dev.env; set +a
```

## CLI

`tungnn.tutor.java.embedding.cli.EmbeddingCli`

```bash
ingest docs/document-translation
search "how are documents translated" --top-k 5
ask "how are documents translated" --llm ollama:qwen2.5:14b
```

## Tests

`mvn -pl modules/java-infra/java-embedding test` runs offline with a fake embedding model and `SimpleVectorStore`.
`EMBEDDING_LIVE_TEST=true mvn -pl modules/java-infra/java-embedding test -Dtest=EmbeddingLiveIT` needs Chroma and Ollama running.
