# spring-vault

Spring Vault (`spring-vault-core`): a `VaultTemplate` with token authentication, the KV v2 secret `secret/java-workspace` loaded into the `Environment` behind the environment variables, and reads and writes through `VaultKeyValueOperations`.

The secret is the one `LlmEnvConfig` in `java-ai` reads, so the tools and this app share the same keys. Why plain Spring Vault and not Spring Cloud Vault: [docs/plans/2026-12-10-vault-secrets.md](../../../../docs/plans/2026-12-10-vault-secrets.md).

## Run

Needs Docker. Start Vault in dev mode (in memory, unsealed, root token `dev-root-token`), seed a secret, then run the app from the repository root:

```bash
docker compose -f modules/spring/spring-projects/spring-vault/compose.yaml up -d
docker compose -f modules/spring/spring-projects/spring-vault/compose.yaml exec -e VAULT_TOKEN=dev-root-token -e VAULT_ADDR=http://127.0.0.1:8200 \
  vault vault kv put secret/java-workspace DEEPSEEK_API_KEY=sk-demo
mvn install -DskipTests
mvn -pl modules/spring/spring-projects/spring-vault spring-boot:run
```

`VAULT_ADDR` and `VAULT_TOKEN` override the defaults in `application.yaml`. Without a reachable Vault the app still starts and logs a warning; the secrets are then absent.

## Try it

```bash
curl localhost:8095/secrets
curl -X PUT localhost:8095/vault/greeting -H 'Content-Type: text/plain' -d hello
curl localhost:8095/vault/greeting
```

`/secrets` shows, for each name in `demo.secret-names`, whether it is set, a masked value and the property source it came from (`systemEnvironment` wins over `vault:secret/java-workspace`). Writes go to `secret/spring-vault-demo` and are not reloaded into the `Environment` until a restart.
