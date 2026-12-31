# Plan: Module `modules/java/java-sample` và sample ôn thi CCDV-F

> Trạng thái: Done · Cập nhật: 2026-12-31 · Module: `modules/java/java-sample`, `modules/java/java-core`, `modules/java/java-base/java-base-starter`, `modules/java/java-infra`, `modules/workspace-rules`

## Context

Gom sample vào một module cha `java-sample` với các sub-module `java-sample-*`, và thêm sample Java để ôn thi Claude Certified Developer – Foundations (CCDV-F), đủ 8 domain.

Đã chốt với bạn: hai sub-module là `java-sample-foundation` (code `java-sample` cũ, giữ nguyên package, cộng sample mới cho `java-foundation`) và `java-sample-anthropic`; sample gọi API thật bằng `ANTHROPIC_API_KEY` chỉ khi bạn chạy `main`, test chạy offline.

Tỷ trọng đề thi (v1.1) lấy từ trang bên thứ ba ([termidy](https://claude.termidy.com/ccdv-f/), [aicertguides](https://aicertguides.com/ccdv-f)), **chưa đối chiếu được bản chính thức**; README và notes phải ghi rõ.

## Hướng làm

- **Quy ước: mỗi thư viện một sample.** Sample của thư viện `java-<tên>` nằm ở `modules/java/java-sample/java-sample-<tên>`. Đợt này chỉ có `foundation` và `anthropic` (SDK bên ngoài); các thư viện trong `java-infra` thêm sau.
- Thêm nhóm layer `sample` (bậc 8) trong `layers.properties` và `LayerRulesTest`: được dùng `component`, `composite` và `base`; không module nào phụ thuộc vào nó. `standalone` hiện chỉ cho dùng `base` nên không đủ cho sample của thư viện.
- Sample Anthropic dùng SDK chính thức `com.anthropic:anthropic-java`, không qua `java-ai`/`java-claude`.
- Chuyển `anthropic-java.version` (3.27.0) và `dependencyManagement` từ `java-infra/pom.xml` lên `java-base-starter/pom.xml` để `java-sample` dùng chung.
- Model mặc định `claude-opus-5-6`, giống repo đang dùng và có trên platform docs. Người implement kiểm tra migration guide của model này trước khi viết sample; đoạn dạy tham số chỉ model cũ nhận phải ghi rõ.
- MCP server sample tự viết JSON-RPC qua stdio (không thêm dependency) để thấy rõ giao thức.
- Test offline: `tungnn.tutor.java.testing.StubServer` và `FixtureUtils`; streaming và `retry-after` cần helper SSE riêng trong test. Kiểm tra cả request gửi đi lẫn cách xử lý response.
- Package mới: `tungnn.tutor.java.sample.anthropic.<domain>`.
- File mẫu của Claude Code đặt tên `*.example.*` để không bị nạp thật.

## Các bước

| Phase | Branch | Base |
| --- | --- | --- |
| 1 | `refactor/java-sample-module` | `origin/master` |
| 2 | `feat/java-sample-anthropic-base` | Phase 1 |
| 3 | `feat/java-sample-foundation-utils` | Phase 1 |
| 4 | `feat/java-sample-anthropic-prompt-security` | Phase 2 |
| 5 | `feat/java-sample-anthropic-agents-tools` | Phase 2 |
| 6 | `feat/java-sample-anthropic-code-eval` | Phase 2 |

Slot gán lúc giao việc theo `.claude/scripts/slots.sh status`. Phase 1 chạy trên slot `java-workspace`; Phase 2-6 chạy khi có slot trống. Phase 2 và 3 song song, Phase 4-6 song song. Mỗi task một `coder`, một PR, merge theo thứ tự stack.

### Phase 1: dựng module (không viết sample mới)

- `git mv modules/java/java-core/java-sample modules/java/java-sample/java-sample-foundation` thành commit riêng.
- Tạo `java-sample/pom.xml` (packaging `pom`); sửa `artifactId`/parent của module con; cập nhật `pom.xml` gốc, `java-core/pom.xml`.
- Thêm nhóm `sample` vào `LayerRulesTest` và `layers.properties` (`java-sample-foundation=sample,8`); ghi quy ước "mỗi thư viện một sample" vào README của `java-sample` và `docs/architecture/overview.md`.
- Dời version SDK; sửa comment trong `java-ai/pom.xml`.
- Docs: README của `java-sample`, `java-sample-foundation`, `java-core`, README gốc; `docs/architecture/overview.md`, `tech-stack.md`; `docs/sdlc/library.md`, `README.md`. Lưu plan này vào `docs/plans/2026-12-31-java-sample-ccdv-f.md`.
- Verify: `mvn -pl modules/java/java-sample/java-sample-foundation,modules/workspace-rules -am verify`; `dependency:tree -Dincludes=com.anthropic` của `java-ai` và `tool-dev-desk-app` vẫn là 3.27.0; `git grep 'java-core/java-sample'` (ngoài `docs/plans`, `docs/decisions`) rỗng; `check-docs`.

### Phase 2: `java-sample-anthropic` (khung, domain 2 và 5)

- Thêm module vào `java-sample/pom.xml` và `layers.properties` (`sample,8`); `AnthropicSampleUtils` (model mặc định, `clientFromEnv()`, in usage).
- Domain 2 (20%): `BasicMessageSample`, `MultiTurnSample`, `StreamingSample`, `ErrorHandlingSample`, `BatchSample`.
- Domain 5 (12%): `EffortSample`, `ModelTierSample`, `TokenCostSample` (bảng giá ghi rõ là ví dụ).
- README, 8 file `notes/01-…` đến `notes/08-…` (viết đầy đủ 02 và 05), ghi chú env trong `docs/guides/configuration.md`.

### Phase 3: sample cho `java-foundation`

- Package `tungnn.tutor.java.core.sample.foundation`, 6-8 class: `ChunkUtils`, `CollectionUtils`, `StringUtils`, `JdbcUtils` (H2), `FileUtils`, `HttpUtils`, `HashUtils`/`EncodingUtils`, `DateTimeUtils`.
- Chưa dùng package `cli` (chưa có trên `master`).

### Phase 4: domain 6 (15%) và 7 (8%)

- `PromptCachingSample`, `ContextWindowSample`, `StructuredOutputSample`, `CitationSample`, `PromptTemplateSample`.
- `PromptInjectionSample`, `GuardrailSample`, `ApiKeySample`.

### Phase 5: domain 1 (17%) và 8 (10%)

- `AgentLoopSample`, `WorkflowPatternsSample`, `ToolRunnerSample`; notes về Agent SDK (không có bản Java) và hooks.
- `ToolUseSample`, `ToolResponseShapingSample`, `McpStdioServerSample`; bảng chọn tool, MCP, skill, subagent, hook.

### Phase 6: domain 4 (10%) và 3 (8%)

- `EvalHarnessSample` (dataset JSONL, chấm bằng code và LLM judge), `FailureDiagnosisSample`.
- `notes/03-claude-code.md` và `examples/claude-code/` (CLAUDE.md, settings, skill, subagent, command mẫu).

Ràng buộc Phase 2-6: không Javadoc (trừ `package-info.java`), message tiếng Anh, `maxTokens` nhỏ; agent không chạy `main` với key thật.

## Verification

Mỗi Phase: `mvn fmt:format`, rồi `env -u ANTHROPIC_API_KEY mvn -pl <module>,modules/workspace-rules -am verify`. Sau khi merge hết: `mvn -B -ntp verify` trên `master`. Bạn tự chạy thử `main` với key thật (tốn tiền; `BatchSample`, effort cao và LLM judge tốn hơn).

## Rủi ro

- Đề thi chưa kiểm chứng.
- Dời `dependencyManagement` lên starter pin 3.27.0 cho mọi module kế thừa; phải so `dependency:tree`.
- Đụng file với utils: `docs/plans/README.md` và `java-foundation/README.md` (dòng nhắc `java-sample (java-core)`); sửa dòng đó sau khi utils Phase 1 merge.

## Kết quả

Xong cả 6 Phase (PR #59, #60, #64, #66, #67, #68, đã merge); `mvn verify` toàn repo pass với `ANTHROPIC_API_KEY` để trống. Chưa chạy `main` nào với API thật; tỷ trọng đề thi chưa đối chiếu bản chính thức.

Cần biết khi làm tiếp:

- MCP server mẫu dùng bản giao thức `2025-11-25` (có `initialize`); bản `2026-07-28` chưa làm.
- `ToolRunnerSample` tắt message threads (`thread(false)`) để giữ lịch sử append-only.
- Chưa sample nào cấu hình refusal `fallbacks`.
