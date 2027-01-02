# Plan: Log đầy đủ mỗi lần call LLM trong java-ai

> Trạng thái: Done · Cập nhật: 2027-01-02 · Module: `modules/java/java-infra/java-composite/java-ai`, `modules/java/java-base/java-logging`, `modules/java/java-base/java-testing`

## Context

Hiện không có log nào ghi lại đầy đủ một lần call LLM: `LlmTimingAdvisor` chỉ ghi thời gian ở `DEBUG`, `ClaudeCliProcess` ghi command/prompt ở `DEBUG`, skill không ghi cost ở `INFO`, và `log4j2.xml` chỉ có console.

Kết quả mong muốn (đã chốt với người dùng):
- Mỗi call một bản ghi ở `INFO`: metadata trước, nội dung (system, messages, reply) để cuối.
- Ra cả console và một file rolling riêng.

## Hướng làm

- **Tên logger chung:** `tungnn.tutor.java.ai.llm.calls`.
- **Decorator `ChatModel`** gắn trong `client/SpringAiLlmClient.java`. Nhờ vậy:
  - mỗi vòng tool là một bản ghi, và prompt được ghi là prompt thật, sau khi mọi advisor đã chạy;
  - cache hit không bị ghi;
  - `ClaudeCliSessionChatModel` (đi qua `LlmClientUtils.of`) cũng được ghi;
  - test kiểm tra kiểu cụ thể của `ChatModelUtils.create` không phải sửa.
- **Skill** (`skill/LlmSkillUtils.run`) không phải `ChatModel` nên log riêng, cùng format.
- Không bọc `TextChatModel` (chỉ là adapter, bọc sẽ log trùng).
- Tái dùng `ChatUsageUtils.replyOf(ChatResponse)` để lấy token, cost, finish reason, reasoning.

Format một bản ghi:

```
LLM call #12 chat OK          (FAILED | CANCELLED; chat | stream | skill)
provider / model / options (temperature, maxTokens, effort) / tools / số message
elapsed / tokens (input, cacheRead, output, thinking) / cost / finish / error
===== system =====
===== user | assistant | tool =====   (theo thứ tự trong Prompt)
===== reasoning =====
===== reply =====                     (kèm tool call và arguments)
===== end of LLM call #12 =====
```

Với skill: metadata gồm skill, model, effort, workDir, cost, token, permissionDenials; nội dung là system prompt, prompt, câu trả lời.

## Phân công

Hai phase chạy song song, mỗi phase một PR vào `master`, không sửa chung file.

| Phase | Slot | Branch |
| --- | --- | --- |
| Phase 1 (code) | `java-workspace-4` | `feat/llm-call-logging` |
| Phase 2 (file log) | `java-workspace-5` | `feat/llm-call-log-file` |

### Phase 1: ghi log trong `java-ai`

1. Package mới `tungnn.tutor.java.ai.log`:
   - `LlmCallLogUtils`: `LOGGER_NAME`, `wrap(ChatModel, LlmProvider)` (không bọc hai lần), `formatChat`, `formatSkill`, bộ đếm `#N`.
   - `LlmCallLoggingChatModel`:
     - chuyển `getOptions()`/`getDefaultOptions()` cho delegate;
     - `call` ném lại đúng instance exception (`ChatUsageAdvisor` cần `ChatModelFailure`), lấy usage từ `partial()` khi lỗi;
     - `stream` gom text, log đúng một lần khi complete, error hoặc cancel;
     - lỗi khi log chỉ `warn`, không làm hỏng call;
     - tắt `INFO` thì không dựng chuỗi.
2. Sửa `client/SpringAiLlmClient.java` (bọc model trong constructor) và `skill/LlmSkillUtils.java`.
3. Không log API key: chỉ lấy các field an toàn, không gọi `toString()` trên options, model hay properties.
4. Test `LlmCallLogUtilsTest`, `LlmCallLoggingChatModelTest` (thứ tự metadata/nội dung, nhiều dòng, failure có partial, stream cancel, không lộ header `Authorization`, mỗi vòng tool một bản ghi).
5. Docs: `java-ai/README.md`, `docs/subsystems/java-ai.md` (sửa luôn câu nói `LlmClientUtils.of` gắn `LlmTimingAdvisor`, code không làm vậy).
6. Lưu plan vào `docs/plans/2027-01-02-llm-call-logging.md` và cập nhật `docs/plans/README.md`.

### Phase 2: file log riêng

1. `java-logging/src/main/resources/log4j2.xml`:
   - `RollingFile` `llm-calls.log`, `createOnDemand="true"`, UTF-8, xoay theo ngày hoặc 50 MB, giữ 30 file;
   - logger trên với `additivity="true"` nên vẫn ra console;
   - biến `LOG_LLM_DIR` (mặc định `logs`, đã git-ignore) và `LOG_LLM_LEVEL` (mặc định `INFO`, `OFF` để tắt).
2. `java-testing/src/main/resources/log4j2-test.xml`: logger này ở `WARN`, không ghi file.
3. Docs: README của `java-logging` và `java-testing`, `docs/guides/configuration.md`, `.env.example`.

## Lưu ý

- Bản ghi chứa toàn bộ prompt và tài liệu, nên console sẽ rất dài và file trong `logs/` giữ dữ liệu của bạn (tối đa khoảng 30 file, đã nén).
- `logs` là đường dẫn tương đối theo thư mục làm việc, nên chạy từ thư mục khác thì file nằm chỗ khác.
- `LOG_LEVEL=WARN` không tắt log call, phải dùng `LOG_LLM_LEVEL=OFF`.
- Call LLM không đi qua `java-ai` thì không được ghi (code main hiện không có chỗ nào như vậy).
- `java-workspace-2` (`refactor/spring-latest`) và `java-workspace-3` (`feat/anthropic-typed-structured-output`) đang bận. Nếu chúng merge trước thì Phase 1 có thể phải rebase.

## Verification

> **Comment (2027-01-02, from Phase 2):** Phase 2 là PR #83. Giữ 30 file `llm-calls-*.log.gz` mới nhất bằng action `Delete`, vì `DefaultRolloverStrategy max` chỉ giới hạn số file trong một ngày.

> **Comment (2027-01-02, from Phase 2):** Các process dùng chung `LOG_LLM_DIR` ghi vào cùng một `llm-calls.log`, khi xoay file có thể mất hoặc trộn log.

> **Comment (2027-01-02, from Phase 2):** Chưa kiểm tra: Dev Desk và jar đóng gói, chuyển ngày thật trong process chạy lâu, và bản ghi đi đầu-cuối từ `java-ai` xuống file (kiểm tra sau khi merge cả hai PR).

- Phase 1:
  - `mvn -pl modules/java/java-infra/java-composite/java-ai -am test`
  - Sau đó `install -DskipTests` và chạy test của `tool-doc-trans-tcm-core`, `java-embedding`, `tool-subtitle-core`.
- Phase 2:
  - `xmllint --noout` cho hai file xml, rồi `mvn -pl modules/java/java-base/java-logging,modules/java/java-base/java-testing -am install`.
  - Smoke test bằng `jshell` trong scratchpad: logger LLM tạo `llm-calls.log` và in console; logger khác không tạo file; `-Dlog.llm.level=OFF` không in gì.
- Cả hai: `mvn fmt:format`, skill `check-docs`.
- Sau khi merge cả hai: chạy một call thật (ví dụ `claude-cli`) và xem `logs/llm-calls.log`.

## Kết quả

Đã merge Phase 2 (PR #83, `6942fec4`) và Phase 1 (PR #84, `53663f71`). Lệch plan:

- `formatChat` là package-private (nhận record `ChatCall`); `formatSkill` nhận `ClaudeCliSkillRequest` và `ClaudeCliResult`.
- Số `#N` được cấp lúc ghi bản ghi, nên theo thứ tự hoàn thành.
- Với `claude-cli`, cost, cacheRead và thinking của vòng tool cuối là tổng cả vòng lặp.

Đã kiểm tra đầu-cuối (2027-01-02) bằng một call `claude-cli` thật từ jar đóng gói của `tool-doc-trans-tcm-core`: bản ghi ra cả console và `llm-calls.log`.

Chưa kiểm tra: provider khác ngoài `claude-cli`, stream và skill với call thật, Dev Desk, chuyển ngày thật trong process chạy lâu.
