# Plans

> Trạng thái: Active · Cập nhật: 2026-12-31 · Module: toàn workspace

Plan ghi lại ý định trước khi làm. Plan không phải mô tả hệ thống hiện tại: nguồn đúng về hiện trạng là code và các doc trong [architecture/](../architecture/overview.md) và [subsystems/](../subsystems/dev-desk.md). Khi xong hoặc bị thay thế, đổi trạng thái ở header và ở bảng dưới.

| Plan | Trạng thái | Ghi chú |
| --- | --- | --- |
| [2026-12-31-anthropic-typed-structured-output.md](2026-12-31-anthropic-typed-structured-output.md) | Active | Sample structured output theo class (`StructuredMessage<T>`), cả streaming, trong `java-sample-anthropic`; PR #82 chưa merge; chưa chạy với API thật |
| [2026-12-31-spring-ai-agent.md](2026-12-31-spring-ai-agent.md) | Done | Demo `spring-ai-agent` (Spring AI Agent 0.8.1, thử nghiệm): graph nhận nuôi chó, checkpoint file; đã merge ở PR #78; chưa chạy với Ollama thật |
| [2026-12-31-spring-ddd-layers.md](2026-12-31-spring-ddd-layers.md) | Done | Chia các demo `spring-projects` thành 4 lớp DDD; đã merge ở PR #74 đến #77 và #79 |
| [2026-12-31-spring-file-import.md](2026-12-31-spring-file-import.md) | Done | Demo `spring-file-import`: upload và import CSV, XLSX, JSON vào SQLite; đã merge ở PR #71 |
| [2026-12-31-spring-keycloak.md](2026-12-31-spring-keycloak.md) | Done | Demo Keycloak hai app (`spring-keycloak-web`, `spring-keycloak-api`), đã merge ở PR #72; chưa thử bằng trình duyệt thật |
| [2026-12-31-cli-args-utils.md](2026-12-31-cli-args-utils.md) | Done | Utils parse argument/option dùng chung (`foundation.cli`) và chuyển các app sang dùng; PR #58, #61, #62, #63, #65; chưa chạy các app end-to-end |
| [2026-12-31-java-sample-ccdv-f.md](2026-12-31-java-sample-ccdv-f.md) | Done | Module `modules/java/java-sample` và sample ôn thi CCDV-F; PR #59, #60, #64, #66, #67, #68; chưa chạy với API thật, đề thi chưa đối chiếu bản chính thức |
| [2026-12-30-jdbc-refactor.md](2026-12-30-jdbc-refactor.md) | Done | Refactor package `jdbc` của `java-foundation`; Phase 1 (PR #55), Phase 2 và 3 (PR #56), chưa merge; chưa kiểm tra trên PostgreSQL, MySQL, Oracle thật |
| [2026-12-30-db-connection-args.md](2026-12-30-db-connection-args.md) | Done | `DbSchemaApp`, `JasperReportApp`, `LiquibaseGenerateChangeLog` nhận kết nối qua args (`ConnectionUtils`); PR #54; chưa chạy Jasper/Liquibase với DB thật |
| [2026-12-29-env-example-inventory.md](2026-12-29-env-example-inventory.md) | Done | `.env.example` chia hai phần: biến phải điền và biến tuỳ chọn do project đặt tên (dạng comment); PR #53; không làm script kiểm tra drift |
| [2026-12-29-java-cron-optimize.md](2026-12-29-java-cron-optimize.md) | Done | `java-cron`: đặt tên lại, lõi generic theo `CronDialect`, method convenience, sửa lỗi, benchmark JMH (PR #47, #49, #50, #51, #52); còn mở: `convert` `QUARTZ` sang `CRON4J` mất dữ liệu, chưa đối chiếu với AWS thật |
| [2026-12-28-tcm-revise-translation.md](2026-12-28-tcm-revise-translation.md) | Draft | TCM translator chạy theo def.yaml dạng steps (engine, actions, verify); dev-desk chỉ còn file, def và cache; **TODO**, chưa thực hiện |
| [2026-12-25-aws-cron-expression.md](2026-12-25-aws-cron-expression.md) | Done | Thêm dialect cron AWS EventBridge cho `java-cron` (`AwsCronUtils`); chưa đối chiếu với AWS thật |
| [2026-12-25-trim-env-example.md](2026-12-25-trim-env-example.md) | Done | `.env.example` chỉ còn 18 biến phải điền; biến tuỳ chọn và default ghi ở README module |
| [2026-12-25-dev-desk-mcp-module.md](2026-12-25-dev-desk-mcp-module.md) | Done | Tách gói `mcp` thành module `tool-dev-desk-mcp`; Phase 1 (PR #38, chuyển job và view xuống core) đã merge; Phase 2 (PR #40, module mới) đã merge |
| [2026-12-24-java-claude-cli-provider.md](2026-12-24-java-claude-cli-provider.md) | Done | Phase 1 (PR #31), Phase 2 (PR #33) và Phase 3 (PR #36) đã merge; chưa kiểm tra bằng lệnh gọi `claude` thật |
| [2026-12-24-video-subtitle.md](2026-12-24-video-subtitle.md) | Active | Phase 1 (PR #30) và Phase 3 (PR #34) đã merge; Phase 2 (dịch) đang chờ merge vào `master`; chưa thử với video và LLM thật |
| [2026-12-17-price-compare.md](2026-12-17-price-compare.md) | Active | Phase 1, 3, 4 và 5 xong (core, CLI, plugin, quy tắc giá của skill product-price-lookup, report bảng phẳng); Shopee/Lazada/generic và 3 shop mới chưa chạy thử trên trang thật |
| [2026-12-10-vault-secrets.md](2026-12-10-vault-secrets.md) | Active | PoC xong: Vault là nguồn tra của `LlmEnvConfig` và demo `spring-vault`; còn bước triển khai Vault thật; kế hoạch 4 Phase đang chờ duyệt |
| [2026-10-24-huggingface-text-translator.md](2026-10-24-huggingface-text-translator.md) | Superseded | Đã làm ở `d905377`, các class bị gỡ ở `af1797b`; Hugging Face nay là `LlmProvider.HUGGING_FACE` trong `java-ai` |

Template: [../templates/plan.md](../templates/plan.md). Đặt tên file `YYYY-MM-DD-<slug>.md`.
