# Plan: Demo spring-ai-agent

> Trạng thái: Active · Cập nhật: 2026-12-31 · Module: `modules/spring/spring-ai-agent`

## Context

Spring AI Agent 0.8.1 (thử nghiệm) cho phép dựng agent nhiều bước dạng graph type-safe. Cần một demo nhỏ về phần lõi của nó, chạy thật bằng Ollama: nhận nuôi chó gồm gợi ý chó, kiểm tra, hỏi lại người dùng và đặt lịch đón.

## Hướng làm

- Module `modules/spring/spring-ai-agent` (cổng 8099), parent `spring-boot-starter-parent` 4.2.0, không dùng parent chung `spring-core` để các demo khác giữ Spring Boot 4.1.1.
- Graph `AdoptionRequest` -> `matchDog` -> `guardrail` -> `refine` -> `schedulePickup` -> `PickupConfirmation`, checkpoint bằng `FileCheckpointStore`, H2 với `schema.sql`/`data.sql`, REST API.
- Không làm: MCP, A2A, RAG, skills, observability.

## Các bước

1. Module, build và quy tắc phân lớp.
2. Graph, tool, REST API.
3. Test bằng `ScriptedChatModel` và tài liệu.

## Verification

- `mvn -pl modules/spring/spring-ai-agent -am verify`
- `mvn -pl modules/workspace-rules -am test`
- `mvn -B -ntp verify -DskipTests` toàn reactor
- Khởi động app khi không có Ollama và gọi `GET /api/dogs`

## Kết quả

Đã làm xong 3 bước. Khác với đề bài:

- Property model của Spring AI 2.1 là `spring.ai.ollama.chat.model` (`...chat.options.model` đã deprecated).
- `refine` là node Java tự ném `InteractionRequiredException` (giữ được con chó đã gợi ý trong output), không dùng `AgentNodes.interrupt`.
- `bookPickup` không có tham số `dogId`; bảng `pickup` thêm cột `run_id` và ràng buộc unique trên `dog_id` để không đặt trùng.
- `matchDog` và `schedulePickup` gọi `ChatClientAgent` bên trong node, mỗi lần là một run riêng, không checkpoint giữa các lượt tool.

Lưu ý về thư viện 0.8.1: khi resume, câu trả lời được giao cho node đầu tiên gọi `consumeResumeValue`. Run lỗi rồi trả lời lại có thể chạy qua node khác trước `refine`, nên các node đó bỏ câu trả lời cũ để "ok" không duyệt một con chó người dùng chưa thấy.

Chưa kiểm tra: chạy với Ollama thật (máy chưa cài), kể cả `AdoptionLiveIT`.
