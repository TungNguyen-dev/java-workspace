# spring-ai-agent

Demo agent nhiều bước để nhận nuôi chó, dựng bằng [Spring AI Agent](https://github.com/spring-projects-experimental/spring-ai-agent) 0.8.1: graph type-safe, tool, guardrail viết bằng Java, dừng lại chờ người dùng trả lời và checkpoint ra file.

**Thử nghiệm:** thư viện thuộc nhóm `org.springframework.experimental.ai`, API còn có thể đổi giữa các bản. Module dùng Spring Boot 4.2.0 và Spring AI 2.1.0 nên đứng riêng, không kế thừa `modules/spring/spring-core/pom.xml`.

## Graph

```text
AdoptionRequest -> matchDog -> guardrail -> refine (chờ trả lời) -"ok"-> schedulePickup -> PickupConfirmation
                     ^              |            |
                     +-- rejectDog -+            |
                     +-- revise <----------------+  (câu trả lời khác "ok")
```

| Node | Việc làm |
| --- | --- |
| `matchDog` | `ChatClientAgent` trả `DogMatch(dogId, reason)`, có tool `searchDogs` |
| `guardrail` | Java kiểm tra chó có trong database và chưa được đặt; sai thì `rejectDog` quay lại `matchDog`, tối đa `agent.max-match-attempts` lần |
| `refine` | Ném `InteractionRequiredException` kèm câu hỏi |
| `schedulePickup` | `ChatClientAgent` gọi tool `bookPickup` |

`bookPickup` không nhận `dogId` từ model: tool được tạo với đúng con chó đã qua guardrail và được người dùng đồng ý. Kết quả trả về đọc từ bảng `pickup`, không lấy từ câu trả lời của model. Mỗi con chó chỉ đặt được một lần, và gọi lại trong cùng một run thì trả booking cũ.

## Chạy

Cần [Ollama](https://ollama.com/download) và một model hỗ trợ tool calling:

```bash
ollama serve                 # bỏ qua nếu Ollama đã chạy
ollama pull qwen3:4b
mvn install -DskipTests
mvn -pl modules/spring/spring-ai-agent spring-boot:run
```

Chạy các lệnh `mvn` từ thư mục gốc repo. App nghe ở cổng 8099 và khởi động được khi chưa có Ollama, chỉ các request cần model mới lỗi (502).

| Cấu hình | Mặc định |
| --- | --- |
| `OLLAMA_NATIVE_BASE_URL` | `http://localhost:11434` |
| `OLLAMA_CHAT_MODEL` (`spring.ai.ollama.chat.model`) | `qwen3:4b` |
| `agent.checkpoint-dir` | `./target/checkpoints` |
| `agent.max-match-attempts` | `3` |

## Thử bằng curl

```bash
curl localhost:8099/api/dogs
curl -H 'Content-Type: application/json' -d '{"text":"I am Lan and I want a calm dog for my apartment."}' localhost:8099/api/adoptions
```

Kết quả là `{"runId": "...", "status": "WAITING", "question": "How about ..."}`. Trả lời bằng `ok` để đặt lịch, hoặc nói điều muốn đổi để được gợi ý lại:

```bash
curl -H 'Content-Type: application/json' -d '{"answer":"a younger one"}' localhost:8099/api/adoptions/<runId>/answer
curl -H 'Content-Type: application/json' -d '{"answer":"ok"}' localhost:8099/api/adoptions/<runId>/answer
```

Khi `status` là `DONE`, `result` chứa booking. Lỗi trả dạng problem detail: 400 (input hoặc `runId` sai), 404 (không có run đang chờ), 409 (không tìm được chó, chó đã bị người khác đặt), 502 (gọi model lỗi).

## Checkpoint và giới hạn

- Sau mỗi node, trạng thái run được ghi vào `agent.checkpoint-dir` và bị xóa khi run xong. Nhờ vậy run đang chờ trả lời được sau khi restart app.
- Database là H2 trong bộ nhớ (`schema.sql`, `data.sql`), nên booking mất khi restart.
- Run lỗi giữa chừng vẫn trả lời lại được. Nếu lỗi xảy ra sau khi câu trả lời đã được ghi vào checkpoint, run chạy tiếp theo câu trả lời cũ; con chó gợi ý mới luôn được hỏi lại.
- Một run đi tối đa 100 node (mặc định của thư viện), tức khoảng hai mươi lần yêu cầu gợi ý lại.

## Test

```bash
mvn -pl modules/spring/spring-ai-agent -am verify
```

Test dùng `ScriptedChatModel` của `spring-ai-agent-test`, không cần Ollama, Docker hay mạng. Test với Ollama thật chỉ chạy khi gọi tường minh:

```bash
OLLAMA_LIVE=true mvn -pl modules/spring/spring-ai-agent -am test -Dtest=AdoptionLiveIT -Dsurefire.failIfNoSpecifiedTests=false
```
