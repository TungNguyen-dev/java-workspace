# Plans

> Trạng thái: Active · Cập nhật: 2026-12-25 · Module: toàn workspace

Plan ghi lại ý định trước khi làm. Plan không phải mô tả hệ thống hiện tại: nguồn đúng về hiện trạng là code và các doc trong [architecture/](../architecture/overview.md) và [subsystems/](../subsystems/dev-desk.md). Khi xong hoặc bị thay thế, đổi trạng thái ở header và ở bảng dưới.

| Plan | Trạng thái | Ghi chú |
| --- | --- | --- |
| [2026-12-24-java-claude-cli-provider.md](2026-12-24-java-claude-cli-provider.md) | Active | Phase 1 (đổi tên thành `java-claude`) đã merge (PR #31), Phase 2 (provider `claude-cli`) đã merge (PR #33); Phase 3 (chuẩn hoá `java-claude`) đã mở PR #36, chờ merge |
| [2026-12-24-video-subtitle.md](2026-12-24-video-subtitle.md) | Active | PR 1 đã merge (#30); PR 3 (plugin, làm trước) đã mở PR #34; PR 2 (dịch) đã code phần core, chưa commit; tùy chọn dịch trong plugin chưa làm |
| [2026-12-17-price-compare.md](2026-12-17-price-compare.md) | Active | Phase 1, 3, 4 và 5 xong (core, CLI, plugin, quy tắc giá của skill product-price-lookup, report bảng phẳng); Shopee/Lazada/generic và 3 shop mới chưa chạy thử trên trang thật |
| [2026-12-10-vault-secrets.md](2026-12-10-vault-secrets.md) | Active | PoC xong: Vault là nguồn tra của `LlmEnvConfig` và demo `spring-vault`; còn bước triển khai Vault thật |
| [2026-10-24-huggingface-text-translator.md](2026-10-24-huggingface-text-translator.md) | Superseded | Đã làm ở `d905377`, các class bị gỡ ở `af1797b`; Hugging Face nay là `LlmProvider.HUGGING_FACE` trong `java-ai` |

Template: [../templates/plan.md](../templates/plan.md). Đặt tên file `YYYY-MM-DD-<slug>.md`.
