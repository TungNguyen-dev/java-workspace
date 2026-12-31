# spring-ai-agent

A multi-step agent demo for adopting a dog, built with [Spring AI Agent](https://github.com/spring-projects-experimental/spring-ai-agent) 0.8.1: a type-safe graph, tools, a guardrail written in Java, a pause that waits for the user's answer, and checkpoints on disk.

**Experimental:** the library belongs to `org.springframework.experimental.ai` and its API may still change between releases. The module uses Spring Boot 4.2.0 and Spring AI 2.1.0, so it stands alone and does not inherit `modules/spring/spring-core/pom.xml`.

## Graph

```text
AdoptionRequest -> matchDog -> guardrail -> refine (waits for an answer) -"ok"-> schedulePickup -> PickupConfirmation
                     ^              |            |
                     +-- rejectDog -+            |
                     +-- revise <----------------+  (any answer other than "ok")
```

| Node | What it does |
| --- | --- |
| `matchDog` | A `ChatClientAgent` returning `DogMatch(dogId, reason)`, with the `searchDogs` tool |
| `guardrail` | Java checks that the dog is in the database and not yet booked; otherwise `rejectDog` goes back to `matchDog`, at most `agent.max-match-attempts` times |
| `refine` | Throws `InteractionRequiredException` with the question |
| `schedulePickup` | A `ChatClientAgent` calling the `bookPickup` tool |

`bookPickup` does not take a `dogId` from the model: the tool is created for the dog that passed the guardrail and that the user accepted. The result is read from the `pickup` table, not from the model's answer. A dog can be booked only once, and a repeated call within the same run returns the existing booking.

## Run

You need [Ollama](https://ollama.com/download) and a model that supports tool calling:

```bash
ollama serve                 # skip if Ollama is already running
ollama pull qwen3:4b
mvn install -DskipTests
mvn -pl modules/spring/spring-ai-agent spring-boot:run
```

Run the `mvn` commands from the repository root. The app listens on port 8099 and starts without Ollama; only the requests that need the model fail (502).

| Setting | Default |
| --- | --- |
| `OLLAMA_NATIVE_BASE_URL` | `http://localhost:11434` |
| `OLLAMA_CHAT_MODEL` (`spring.ai.ollama.chat.model`) | `qwen3:4b` |
| `agent.checkpoint-dir` | `./target/checkpoints` |
| `agent.max-match-attempts` | `3` |

## Try it with curl

```bash
curl localhost:8099/api/dogs
curl -H 'Content-Type: application/json' -d '{"text":"I am Lan and I want a calm dog for my apartment."}' localhost:8099/api/adoptions
```

The response is `{"runId": "...", "status": "WAITING", "question": "How about ..."}`. Answer `ok` to book the pickup, or say what you want changed to get another suggestion:

```bash
curl -H 'Content-Type: application/json' -d '{"answer":"a younger one"}' localhost:8099/api/adoptions/<runId>/answer
curl -H 'Content-Type: application/json' -d '{"answer":"ok"}' localhost:8099/api/adoptions/<runId>/answer
```

When `status` is `DONE`, `result` holds the booking. Errors are returned as problem details: 400 (bad input or `runId`), 404 (no run waiting), 409 (no dog found, or the dog was booked by someone else), 502 (the model call failed).

## Checkpoints and limits

- The state of a run is written to `agent.checkpoint-dir` after every node and removed when the run ends, so a waiting run can still be answered after a restart.
- The database is in-memory H2 (`schema.sql`, `data.sql`), so bookings are lost on restart.
- A run that failed half-way can be answered again. If it failed after the answer was checkpointed, it continues with the old answer; a newly suggested dog is always asked about again.
- A run visits at most 100 nodes (the library default), which is about twenty requests for another suggestion.

## Test

```bash
mvn -pl modules/spring/spring-ai-agent -am verify
```

Tests use `ScriptedChatModel` from `spring-ai-agent-test` and need no Ollama, Docker or network. The test against a real Ollama runs only when asked for:

```bash
OLLAMA_LIVE=true mvn -pl modules/spring/spring-ai-agent -am test -Dtest=AdoptionLiveIT -Dsurefire.failIfNoSpecifiedTests=false
```
