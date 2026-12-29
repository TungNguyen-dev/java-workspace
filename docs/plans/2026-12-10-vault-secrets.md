# Plan: Vault cho secrets của workspace

> Trạng thái: Active · Cập nhật: 2026-12-29 · Module: `modules/java/java-infra/java-composite/java-ai`, `modules/spring/spring-projects/spring-vault`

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

## Kế hoạch triển khai phần còn lại (đề xuất 2026-12-29, chờ duyệt)

Hiện trạng (2026-12-29): chưa Phase nào được làm, chưa sửa code. `master` ở `4e4ffe7c` (PR #44), slot 2-6 trống. Docker daemon đã chạy được (29.10.2) nên `VaultDemoTest` và bước tích hợp không còn bị chặn.

Phase 1-3 chạy song song và không sửa trùng file; Phase 4 bắt đầu sau khi cả ba đã merge. Phạm vi thu gọn, nếu chưa dựng Vault server thật: chỉ Phase 1 và phần chạy `VaultDemoTest` của Phase 3, dùng được với Vault dev mode.

| Phase | Slot | Branch | Nội dung |
| --- | --- | --- | --- |
| 1 | `java-workspace-3` | `feat/vault-token-file` | `VaultSecretSource` đọc `<HOME>/.vault-token` khi `VAULT_TOKEN` trống (đọc lại ở mỗi `fetch()`, `HOME` lấy từ env); tin CA riêng qua `VAULT_CACERT`; test, `docs/guides/configuration.md`, `.env.example` |
| 2 | `java-workspace-4` | `feat/vault-server-setup` | `tools/vault/`: compose server mode (`raft`, TLS, audit), policy chỉ đọc và admin, AppRole và userpass, `init-tls.sh`, `bootstrap.sh`, `import-env.sh`, README |
| 3 | `java-workspace-5` | `feat/spring-vault-approle` | Chạy `VaultDemoTest`; demo `spring-vault` đăng nhập AppRole, gia hạn token, tin `VAULT_CACERT`; thêm `VaultAppRoleTest` |
| 4 | slot trống | `feat/vault-e2e-closeout` | Kiểm tra tích hợp ba phần với Vault server tạm (port và project riêng, giá trị giả), cập nhật plan và index |

Tên dùng chung: secret `secret/java-workspace`; policy `java-workspace-read`, `java-workspace-admin`, `spring-vault-demo`; AppRole `spring-vault-demo` (`token_ttl=1h`, `token_max_ttl=24h`); user `ws-reader` (chỉ đọc, `token_ttl=12h`) và `ws-admin`.

Quyết định đề xuất: cấu hình đặt ở `tools/vault/`; unseal key chia 3 phần, ngưỡng 2; `java-ai` không làm AppRole.

### Chi tiết Phase 1

- Ưu tiên `VAULT_TOKEN`; khi trống mới đọc `<HOME>/.vault-token` (rồi `USERPROFILE`), không dùng `user.home` để test không đọc phải token thật.
- Không có token: lỗi vẫn chứa `VAULT_TOKEN is not set`. Token từ file bị 403: gợi ý `run vault login`. Không in giá trị token.
- `VAULT_CACERT` là file PEM, nạp vào `SSLContext` của `HttpClient`; file hỏng thì fail-open. Không hỗ trợ `VAULT_SKIP_VERIFY`, không thêm dependency.
- `.env.example` chỉ thêm một dòng comment, không thêm biến `VAULT_*`.

### Chi tiết Phase 2

- Image `hashicorp/vault:1.20`, port `127.0.0.1:${VAULT_PORT:-8200}`, volume riêng cho data và log, TLS ở `$HOME/.java-workspace/vault/tls` (ngoài repo).
- `java-workspace-read`: chỉ `read` trên `secret/data/java-workspace`. `java-workspace-admin`: thêm `create`, `update`, `patch` và `read` metadata. `spring-vault-demo`: đọc secret chung, ghi `secret/data/spring-vault-demo`.
- `bootstrap.sh` idempotent, không tạo user hay mật khẩu. `import-env.sh` chỉ đọc các key được nêu tên, đẩy qua stdin để giá trị không nằm trong argv hay log.

### Chi tiết Phase 3

- Chạy `VaultDemoTest` trước, sửa nếu fail.
- `DemoProperties` thêm `authentication` (`TOKEN` mặc định, `APPROLE`), `roleId`, `secretId`, `caCert`; gia hạn token qua `LifecycleAwareSessionManager`.
- `VaultAppRoleTest`: đọc được secret chung, ghi vào đó bị 403.

### Việc chỉ người dùng làm được

1. Tạo TLS, khởi động Vault, `vault operator init`, cất unseal key ngoài máy, unseal sau mỗi lần restart.
2. Chạy `bootstrap.sh`, tạo `ws-admin` và `ws-reader`, thu hồi root token.
3. Nạp key thật, rồi xóa key khỏi `dev.env` và `llm.properties`.
4. Kiểm tra đầu-cuối với key thật; backup bằng `vault operator raft snapshot save`.

Rủi ro: `VaultDemoTest` chưa từng chạy nên có thể fail; API AppRole và SSL của `spring-vault-core` 4.1.2 cần kiểm tra trong jar; Vault thật và dev compose cùng dùng port 8200; `docker compose down -v` xóa dữ liệu raft.

## Verification

- `LlmEnvConfigTest` (`java-ai`): thứ tự env → Vault → file, path và namespace, Vault 403 hoặc thiếu token thì rơi về file và có lỗi trong `configHint()`.
- `VaultDemoTest` (`spring-vault`, cần Docker): Testcontainers Vault, secret vào `Environment` với nguồn `vault:secret/java-workspace`, ghi và đọc qua `VaultTemplate`.
- Đầu-cuối: các bước 1-3 ở trên, `tools/run-jar.sh tool-ai-usage-core-<version>-all --days 1` vẫn trả số dư DeepSeek khi key chỉ nằm trong Vault.

## Kết quả

- `LlmEnvConfig` đọc Vault: commit `feat(ai): read LLM settings from a Vault KV v2 secret`.
- Demo `spring-vault` trên `spring-vault-core`, không dùng Spring Cloud Vault như dự kiến (lý do ở trên).
- Lúc làm PoC chưa chạy được `VaultDemoTest` và bước đầu-cuối vì máy không có Docker daemon.
- Chạy thử 2026-12-29 với Vault dev mode và secret giả: `LlmEnvConfigTest` (10/10) và `VaultDemoTest` (2/2) pass; app `spring-vault` đọc, ghi được; `LlmEnvConfig` đọc được key từ Vault, token sai thì báo HTTP 403 trong `configHint()`. Bước đầu-cuối với `tool-ai-usage-core` và key thật vẫn chưa chạy.

> **Comment (2026-12-29, from chạy thử):** `VaultDemoTest` đã pass nên Phase 3 không còn rủi ro "chưa từng chạy". `compose.yaml` của `spring-vault` trước đó publish port `8200` trên mọi interface với root token công khai; đã đổi thành `127.0.0.1:8200:8200`.
