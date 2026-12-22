# Plan: Vault cho secrets của workspace

> Trạng thái: Active · Cập nhật: 2026-12-16 · Module: `modules/java/java-infra/java-composite/java-ai`, `modules/spring/spring-projects/spring-vault`

## Context

Secret của workspace (API key LLM, `ANTHROPIC_ADMIN_KEY`, key AWS, ...) đang nằm dạng plaintext ở ba chỗ: `dev.env` ở root, `llm.properties` trong data dir của Dev Desk, và biến môi trường của shell. Hệ quả:

- Mỗi máy hoặc mỗi thư mục dữ liệu giữ một bản sao, đổi key phải sửa nhiều nơi.
- File plaintext dễ lọt vào backup, log hoặc commit nhầm.
- Không có audit ai đã đọc key, cũng không thu hồi theo từng ứng dụng được.

Mục tiêu PoC: một nguồn secret tập trung mà tool CLI, plugin Dev Desk và app Spring Boot cùng đọc được, không bắt buộc (không có Vault thì mọi thứ chạy như cũ).

## So sánh

| Phương án | Ưu | Nhược |
| --- | --- | --- |
| `dev.env` + `llm.properties` (hiện tại) | Không cần hạ tầng | Plaintext, nhiều bản sao, không audit |
| Keychain macOS / 1Password CLI | Mã hóa sẵn, không cần server | Gắn với máy hoặc dịch vụ trả phí, Java phải gọi tiến trình ngoài, không dùng chung cho container |
| HashiCorp Vault KV v2 | Một nguồn chung, có version, policy và audit, token có TTL | Phải chạy server; dev mode mất dữ liệu khi tắt, server thật cần storage và unseal |

Chọn Vault vì cả Java tool lẫn Spring Boot đều đọc được qua HTTP, và có policy theo từng ứng dụng.

## Hướng làm

Một secret KV v2 dùng chung, mặc định `secret/java-workspace`, key là đúng tên biến môi trường (`DEEPSEEK_API_KEY`, `GEMINI_API_KEY`, ...). Nhờ vậy không phải đổi tên khóa nào trong code.

### Tool và plugin: `LlmEnvConfig` (`java-ai`)

- `VaultSecretSource` gọi `GET {VAULT_ADDR}/v1/<mount>/data/<path>` bằng JDK `HttpClient`, header `X-Vault-Token`, tùy chọn `X-Vault-Namespace`.
- Thứ tự tra: biến môi trường → Vault → `llm.properties`. Chi tiết và tên biến: [guides/configuration.md](../guides/configuration.md#thứ-tự-tra-giá-trị-của-java-ai).
- Không dùng Spring Vault ở đây: `java-ai` được đóng vào zip plugin và chạy trong `IsolatedPluginClassLoader` ([ADR 0004](../decisions/0004-plugin-classloader-rules.md)), không có Spring context. Thêm `spring-vault-core` sẽ kéo thêm dependency vào mọi plugin, trong khi chỉ cần một lời gọi GET.
- Fail-open với timeout 3 giây: Vault lỗi thì rơi xuống file, lỗi hiện trong `configHint()`.
- `VAULT_*` chỉ đọc từ biến môi trường thật, để token không nằm trong chính nguồn mà nó mở khóa.

### App Spring Boot: demo `spring-vault`

- Định dùng Spring Cloud Vault (`spring.config.import: vault://`), nhưng không có release train nào hợp với Boot 4.1.1: 2025.1.x dành cho Boot 4.0, còn 2026.0.0 đòi Boot 4.2 (compatibility verifier chặn lúc khởi động).
- Vì vậy demo dùng thẳng `spring-vault-core` 4.1.2 (build trên Framework 7.0, cùng dòng với Boot 4.1.1). `VaultSecretsLoader` đọc secret và chèn `MapPropertySource` ngay sau `systemEnvironment`, cùng thứ tự ưu tiên với `LlmEnvConfig`.
- Khi các demo lên Boot 4.2 thì chuyển sang Spring Cloud Vault 2026.0.x để có `spring.config.import`, refresh và renew token tự động.

## Các bước

1. Chạy Vault dev bằng `modules/spring/spring-projects/spring-vault/compose.yaml` (root token `dev-root-token`, port 8200).
2. Nạp secret từ `dev.env` (bạn tự chạy để giá trị không đi qua chat hay log):
   ```bash
   docker compose -f modules/spring/spring-projects/spring-vault/compose.yaml exec -e VAULT_TOKEN=dev-root-token -e VAULT_ADDR=http://127.0.0.1:8200 \
     vault vault kv put secret/java-workspace DEEPSEEK_API_KEY=... GEMINI_API_KEY=...
   ```
3. Chạy tool với `VAULT_ADDR=http://127.0.0.1:8200 VAULT_TOKEN=dev-root-token` sau khi bỏ key khỏi env và `llm.properties`.

## Bước tiếp theo (chưa làm)

- Vault thật thay cho dev mode: storage `raft` trên ổ cứng, unseal bằng key giữ ngoài máy, TLS.
- Không dùng root token: tạo policy chỉ cho `read` trên `secret/data/java-workspace` và token có TTL; với app chạy lâu thì dùng AppRole.
- Token cho shell: `vault login` ghi `~/.vault-token`; có thể cho `VaultSecretSource` đọc file này khi `VAULT_TOKEN` trống.
- Bỏ dần key khỏi `dev.env`, chỉ giữ tên biến trong `.env.example`.

## Verification

- `LlmEnvConfigTest` (`java-ai`): thứ tự env → Vault → file, path và namespace, Vault 403 hoặc thiếu token thì rơi về file và có lỗi trong `configHint()`.
- `VaultDemoTest` (`spring-vault`, cần Docker): Testcontainers Vault, secret vào `Environment` với nguồn `vault:secret/java-workspace`, ghi và đọc qua `VaultTemplate`.
- Đầu-cuối: các bước 1-3 ở trên, `tools/run-jar.sh tool-ai-usage-core-<version>-all --days 1` vẫn trả số dư DeepSeek khi key chỉ nằm trong Vault.

## Kết quả

- `LlmEnvConfig` đọc Vault: commit `feat(ai): read LLM settings from a Vault KV v2 secret`.
- Demo `spring-vault` trên `spring-vault-core`, không dùng Spring Cloud Vault như dự kiến (lý do ở trên).
- Chưa chạy `VaultDemoTest` và bước đầu-cuối vì máy làm PoC không có Docker daemon.
