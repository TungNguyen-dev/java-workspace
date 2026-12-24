# 0001. Dựng ChatModel thủ công, không dùng auto-config của Spring AI

> Trạng thái: Accepted · Cập nhật: 2026-12-06 · Module: `modules/java/java-infra/java-composite/java-ai`

## Bối cảnh

Workspace gọi nhiều provider LLM (Anthropic, DeepSeek, Google GenAI, Mistral, Ollama, các endpoint tương thích OpenAI...). Mỗi starter của Spring AI tự đăng ký bean `ChatModel` của nó.

## Quyết định

`java-ai` dựng `ChatModel` bằng code, qua `ChatModelFactory` cho từng provider, chọn bởi `ChatModelUtils.factoryFor(LlmProvider)`. Không dùng auto-configuration.

## Lý do

Lý do tổng quát của thiết kế `java-ai` chưa được ghi lại ngoài việc README nêu module là "built on Spring AI ... without auto-configuration".

Có một lý do được ghi cho một tình huống cụ thể. Plan Hugging Face cũ ([../plans/2026-10-24-huggingface-text-translator.md](../plans/2026-10-24-huggingface-text-translator.md), mục 1) viết rằng thêm `spring-ai-starter-model-openai` sẽ tự tạo thêm một `ChatModel` và xung đột với `ChatClient.Builder` đang auto-config từ Google GenAI trong đường dịch tài liệu, nên chọn dựng client thủ công. Đó là lý do cho quyết định ở lần đó, không phải lý do chung.

## Hệ quả

- Thêm provider là sửa `LlmProvider` và (nếu cần) thêm factory, xem [../guides/add-llm-provider.md](../guides/add-llm-provider.md).
- Hiện không `pom.xml` nào trong repo dùng artifact `spring-ai-starter-*` (đã kiểm tra bằng `git grep`); module dùng artifact model của Spring AI.

## Nguồn

- `modules/java/java-infra/java-composite/java-ai/README.md`
- `docs/plans/2026-10-24-huggingface-text-translator.md`, mục 1
