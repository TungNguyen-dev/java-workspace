# Plan: `java-claude` chỉ lo CLI, `java-ai` dùng Claude CLI như một API provider

> Trạng thái: Active · Cập nhật: 2026-12-25 · Module: `modules/java/java-infra/java-component/java-claude`, `modules/java/java-infra/java-composite/java-ai`

**Mục tiêu:** tool chọn Claude CLI giống mọi provider khác và chỉ làm việc với `java-ai`.

**Ranh giới giữa hai module:**
- API: nằm ở `java-ai`, chuẩn hoá trên Spring AI.
- `claude-cli`: logic custom nằm ở `java-claude`; `java-ai` chỉ adapt sang interface của Spring AI.
- `java-claude` chỉ chứa code liên quan tới CLI.

## PR 1: đổi tên và thu gọn module
- `java-claude-code` → `java-claude` (thư mục, `artifactId`), giữ package `tungnn.tutor.java.claude`
- Xoá phần SDK (`client`, `config`, `message`, `stream`, `structured`, `token`, `tool`) và test của chúng
- Giữ `cli`, `ClaudeException`, dependency `anthropic-java`
- Sửa `pom.xml`, `layers.properties`, `.env.example`, README, `docs/`
- Sẽ mất token counting và prompt caching, mình không thấy `java-ai` có hai phần này

## PR 2: chuẩn hoá provider

> **Comment (2026-12-25, từ PR 1):** `ClaudeCliProcess` không đổi environment của process con, nên `claude` nhận cả `ANTHROPIC_API_KEY`. Có thể bị tính tiền theo API thay vì dùng login Claude Code; chưa kiểm chứng.

> **Comment (2026-12-25, từ PR 1):** `cli` chỉ dùng `Model` và `ObjectMappers`, nên có thể thu `anthropic-java` về `anthropic-java-core`; chưa thử, nằm ngoài PR 2.

> **Comment (2026-12-25, khi giao PR 2):** `--skill` và `--claude-session` chỉ dùng với `claude-cli` và loại trừ nhau; `TCM_CLAUDE_SKILL` nếu được set cũng chọn skill engine, `--skill` được ưu tiên; dev-desk điền skill name là chạy skill, session là một field riêng.
- Gộp `claude-chat`, `claude-session`, `claude-skill` thành một provider `claude-cli`
- Bỏ `isEngine()`, `asChat()`, `chatKeys()` trong `LlmProvider`
- Session và skill thành lựa chọn riêng của tool, không còn là provider:
  - skill: có `--skill <name>` thì chạy qua `LlmSkillUtils`
  - session: thêm cờ `--claude-session`
- `tool-doc-trans-tcm-core` thôi dùng trực tiếp `ClaudeCliOptions`; `java-ai` dựng options và session model
- Cập nhật `tool-llm-core`, `tool-doc-trans-core`, `tool-doc-trans-tcm-core`, `plugin-doc-trans` của dev-desk
- Tên cũ bị từ chối kèm thông báo tên mới, như cách repo đang làm với biến cũ
- Giữ cache key phân biệt được bản dịch thường và bản dịch theo session

> **Comment (2026-12-25, từ PR 2):** đã làm xong ở `java-workspace-3` (`refactor/claude-cli-provider`), `mvn install` pass, chưa commit.

> **Comment (2026-12-25, từ PR 2):** `claude -p` luôn dùng `ANTHROPIC_API_KEY` nếu biến này được set ([tài liệu](https://code.claude.com/docs/en/authentication)), nên câu "dùng login Claude Code" trong README của `java-claude` và `.env.example` không đúng khi key được export. Chưa đổi hành vi; cần quyết định bỏ key khỏi process con hay sửa tài liệu.

> **Comment (2026-12-25, từ PR 2):** thay đổi hành vi: ô Skill name trống ở dev-desk nghĩa là không chạy skill; `TCM_CLAUDE_SKILL` đang set sẽ biến mọi bản dịch `claude-cli` thành chạy skill; tên provider cũ trong `DEV_DESK_DEFAULT_PROVIDER` bị bỏ qua và rơi về `dummy` mà không báo lỗi; cache `claude-chat:` bị miss một lần.

> **Comment (2026-12-25, từ PR 2):** `ClaudeCliMode` trong `java-claude` còn ba tên cũ và chỉ test của nó dùng, có thể xoá ở việc sau.

## PR 3: chuẩn hoá `java-claude` và cách `java-ai` dùng nó

Branch từ `refactor/claude-cli-provider` sau khi PR 2 được commit và push, không chờ merge.

`java-claude` chỉ còn phần CLI:
- Bỏ dependency `anthropic-java`: `ClaudeCliOptions` nhận model là `String`, `ClaudeCliProcess` parse JSON bằng Jackson thay cho `ObjectMappers` của SDK
- Xoá `ClaudeCliMode` cùng test của nó
- Chuyển `ClaudeException` vào package `cli`, đổi tên thành `ClaudeCliException`

`java-ai` dùng `java-claude` cho toàn bộ logic của `claude-cli`:
- Chuyển sang `java-claude`: cộng cost và token giữa các lượt (phần tính trên `ClaudeCliResult` của `ClaudeCliRoundUsage`), đọc timeout và các biến `CLAUDE_CLI_*` (đang lặp ở `ClaudeCliChatModelFactory` và `LlmSkillUtils`)
- Giữ ở `java-ai`: `ClaudeCliChatModel`, `ClaudeCliSessionChatModel`, `ClaudeCliChatOptions`, mapping message và tool sang prompt, metadata của Spring AI
- Module trong `tool-core` không phụ thuộc trực tiếp vào `java-claude`; thêm rule trong `workspace-rules` để giữ điều này

Đã xác nhận (2026-12-25): `ClaudeCliProcess` bỏ `ANTHROPIC_API_KEY` khỏi environment của process con để `claude-cli` luôn dùng login. Biến này vẫn giữ nguyên cho các API call thật qua `java-ai`.

## Kiểm tra
- Slot `java-workspace-3`, mỗi PR một branch; `mvn install` ở root của slot
- `git grep` để chắc không còn tên cũ
- Commit và mở PR chỉ khi bạn yêu cầu

## Đã xác nhận khi duyệt plan
1. Gộp thành một tên `claude-cli` là breaking change cho CLI flag, biến môi trường và dev-desk.
   README của TCM ghi `--translate-engine` đã bị bỏ để chọn engine bằng provider, nên PR 2 đảo lại một phần quyết định đó.
2. Xoá phần SDK là cách mình hiểu câu "gọi API thì dùng `java-ai`".

Các PR làm tuần tự nên mình lập plan trực tiếp, không dùng `slot-planner`.

## Tiến độ (2026-12-25)
- PR 1: đã làm xong ở `java-workspace-3` (`refactor/rename-java-claude`), `mvn install` pass; đã merge (#31).
- PR 2: đã mở PR #33, chờ merge.
- PR 3: chưa làm.
