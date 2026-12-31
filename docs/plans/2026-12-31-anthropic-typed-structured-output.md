# Plan: Structured output theo class (`StructuredMessage<T>`) cho `java-sample-anthropic`

> Trạng thái: Active · Cập nhật: 2026-12-31 · Module: `modules/java/java-sample/java-sample-anthropic`

## Context

`StructuredOutputSample` dùng schema viết tay, parse bằng `ObjectMapper` và không streaming. `StreamingSample` chỉ trả về `Message` thường. Cần thêm sample dùng API theo class của SDK (`outputConfig(Class<T>)`, `StructuredMessage<T>`), cả non-streaming và streaming, để so sánh hai cách.

Đã kiểm tra với `anthropic-java-core` 3.27.0:

- `StructuredOutputConfig.<T>builder().effort(...).format(T.class)` gửi được cả `effort` và schema.
- Enum Java sinh ra `enum` trong schema theo `name()`; SDK tự thêm `additionalProperties: false` và `required`.
- `MessageAccumulator.message(Class<T>)` ném `IllegalStateException` nếu chưa nhận `message_stop`.
- `StructuredTextBlock.text()` parse lazy, ném `AnthropicInvalidDataException` khi JSON hỏng hoặc giá trị enum lạ.

## Hướng làm

- Giữ nguyên `StructuredOutputSample`, thêm `prompt/TypedStructuredOutputSample` với `extract` và `extractStreaming`.
- `Ticket(Category category, Urgency urgency, String summary)`, trong đó `Category { BILLING, BUG, OTHER }`, `Urgency { LOW, HIGH }`. Vẫn kiểm tra `summary` không blank.
- Dùng lại `StructuredOutputSample.Status`.
- Kiểm tra `stop_reason` trước khi đọc `Ticket`: `MAX_TOKENS` → `TRUNCATED`, `REFUSAL` → `REFUSED`, `SCHEMA_ENFORCEMENT_FAILED` → `SCHEMA_FAILED`, khác `END_TURN` → `INCOMPLETE`. Parse lỗi hoặc không có text block → `INVALID`.
- Streaming: thiếu `message_stop` → `INCOMPLETE`, không gọi `accumulator.message(Ticket.class)`.
- Non-streaming retry một lần khi `SCHEMA_FAILED`; streaming không retry vì delta đã đẩy ra `onText` không rút lại được.

## Các bước

### Phase 1: sample, test, fixture, notes (một PR)

Slot `java-workspace-3`, branch `feat/anthropic-typed-structured-output` từ `origin/master`.

1. Thêm `TypedStructuredOutputSample` (model `DEFAULT_MODEL`, `maxTokens(1024)`, effort `LOW`, user message giống sample cũ).
2. Thêm `TypedStructuredOutputSampleTest`:
   - body request có `effort`, `format.type = json_schema`, `enum`, `additionalProperties = false`; retry đúng một lần sau `SCHEMA_FAILED`;
   - `TRUNCATED`, `REFUSED`, `INVALID`;
   - streaming thành công; stream cụt trước `message_stop` → `INCOMPLETE`; `max_tokens` → `TRUNCATED`.
3. Thêm fixture trong `src/test/resources/fixtures/prompt/`: `ticket-typed.json`, `ticket-typed-invalid.json`, `ticket-stream.sse`, `ticket-stream-cut.sse`, `ticket-stream-max-tokens.sse`.
4. Cập nhật `notes/06-prompt-context.md` và `notes/02-applications-integration.md`.

## Verification

```bash
mvn fmt:format -pl modules/java/java-sample/java-sample-anthropic
mvn -pl modules/java/java-sample/java-sample-anthropic -am test
```

Không chạy `main` (gọi API thật, tốn tiền). Không đọc `*.env`.

Chưa kiểm tra: API thật có chấp nhận key `$schema` trong schema SDK sinh ra hay không.

## Kết quả

Phase 1 đã xong, nằm ở PR #82, **chưa merge** nên plan vẫn `Active`.

- Thêm `TypedStructuredOutputSample`, `TypedStructuredOutputSampleTest` (5 test), 5 fixture và cập nhật `notes/02`, `notes/06`. Không sửa `StructuredOutputSample`, `StreamingSample` và test của chúng.
- `mvn fmt:format` rồi `mvn -pl modules/java/java-sample/java-sample-anthropic -am test`: 61 test, 0 failure, 0 error, 0 skipped.
- Khác plan: ngoài `summary`, `category` hoặc `urgency` bị thiếu (`null`) cũng trả về `INVALID`, để `OK` không bao giờ kèm `Ticket` thiếu trường.
- Chưa kiểm tra: chưa chạy `main` với API thật, nên chưa biết API có chấp nhận schema SDK sinh ra (kể cả key `$schema`) hay không.
