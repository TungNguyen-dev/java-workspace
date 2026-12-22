package tungnn.tutor.java.ai.config.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.provider.LlmEffort;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.testing.StubServer;
import tungnn.tutor.java.testing.StubServer.Reply;

class LlmEnvConfigTest {

    private static final String SECRET = """
        {"data":{"data":{"DEEPSEEK_API_KEY":"from-vault","OPENAI_API_KEY":"vault-openai"},"metadata":{"version":3}}}
        """;

    @TempDir
    Path dir;

    private void writeProperties(String content) throws IOException {
        Files.writeString(dir.resolve(LlmEnvConfig.CONFIG_FILE), content);
    }

    private static Map<String, String> vaultEnv(String baseUrl) {
        var env = new HashMap<String, String>();
        env.put("VAULT_ADDR", baseUrl);
        env.put("VAULT_TOKEN", "root-token");
        return env;
    }

    @Test
    void shouldReadEnvironmentThenFiles() throws IOException {
        writeProperties("DEEPSEEK_API_KEY=from-file\nOPENAI_API_KEY=file-openai\n");
        var env = Map.of("DEEPSEEK_API_KEY", "from-env");

        var lookup = LlmEnvConfig.of(env::get, dir).lookup();

        assertThat(lookup.apply("DEEPSEEK_API_KEY")).isEqualTo("from-env");
        assertThat(lookup.apply("OPENAI_API_KEY")).isEqualTo("file-openai");
        assertThat(lookup.apply("MISSING")).isNull();
    }

    @Test
    void shouldPreferVaultOverTheFilesButNotOverTheEnvironment() throws Exception {
        writeProperties("DEEPSEEK_API_KEY=from-file\nOPENAI_API_KEY=file-openai\nGROQ_API_KEY=file-groq\n");
        try (var server = StubServer.start(request -> Reply.ok(SECRET))) {
            var env = vaultEnv(server.baseUrl());
            env.put("OPENAI_API_KEY", "env-openai");

            var lookup = LlmEnvConfig.of(env::get, dir).lookup();

            assertThat(lookup.apply("DEEPSEEK_API_KEY")).isEqualTo("from-vault");
            assertThat(lookup.apply("OPENAI_API_KEY")).isEqualTo("env-openai");
            assertThat(lookup.apply("GROQ_API_KEY")).isEqualTo("file-groq");
            assertThat(server.requests()).singleElement().satisfies(request -> {
                assertThat(request.path()).isEqualTo("/v1/secret/data/java-workspace");
                assertThat(request.header("X-Vault-Token")).isEqualTo("root-token");
            });
        }
    }

    @Test
    void shouldUseTheConfiguredSecretPathAndNamespace() throws Exception {
        try (var server = StubServer.start(request -> Reply.ok(SECRET))) {
            var env = vaultEnv(server.baseUrl() + "/");
            env.put("VAULT_SECRET_PATH", "/kv/team/llm/");
            env.put("VAULT_NAMESPACE", "admin");

            LlmEnvConfig.of(env::get, dir).lookup();

            assertThat(server.requests()).singleElement().satisfies(request -> {
                assertThat(request.path()).isEqualTo("/v1/kv/data/team/llm");
                assertThat(request.header("X-Vault-Namespace")).isEqualTo("admin");
            });
        }
    }

    @Test
    void shouldFallBackToTheFilesAndExplainWhenVaultFails() throws Exception {
        writeProperties("DEEPSEEK_API_KEY=from-file\n");
        try (var server = StubServer.start(request -> new Reply(403, "{\"errors\":[\"permission denied\"]}"))) {
            var config = LlmEnvConfig.of(vaultEnv(server.baseUrl())::get, dir);

            var lookup = config.lookup();

            assertThat(lookup.apply("DEEPSEEK_API_KEY")).isEqualTo("from-file");
            assertThat(config.configHint())
                    .contains("Vault at " + server.baseUrl())
                    .contains("Vault read failed: HTTP 403");
        }
    }

    @Test
    void shouldExplainAMissingTokenWithoutCallingVault() throws Exception {
        try (var server = StubServer.start(request -> Reply.ok(SECRET))) {
            var config = LlmEnvConfig.of(Map.of("VAULT_ADDR", server.baseUrl())::get, dir);

            assertThat(config.lookup().apply("DEEPSEEK_API_KEY")).isNull();
            assertThat(config.configHint()).contains("VAULT_TOKEN is not set");
            assertThat(server.requests()).isEmpty();
        }
    }

    @Test
    void shouldReadTheDefaultSettingsOfAPrefix() {
        var env = Map.of(
                "NEW_PROVIDER", "deepseek",
                "NEW_MODEL", "deepseek-v4-flash",
                "NEW_EFFORT", "high",
                "NEW_TEMPERATURE", "0.5");
        var config = LlmEnvConfig.of(env::get, dir);

        assertThat(config.defaultSettings("NEW"))
                .isEqualTo(new LlmSettings(LlmProvider.DEEPSEEK, LlmModel.DEEPSEEK_V4_FLASH, LlmEffort.HIGH, 0.5));
        assertThat(config.defaultSettings("OLD")).isNull();
    }

    @Test
    void shouldRejectAModelWithoutAProviderAndAnInvalidCombination() {
        var legacy = LlmEnvConfig.of(Map.of("NEW_MODEL", "claude-chat-sonnet-5.5")::get, dir);
        var invalid = LlmEnvConfig.of(Map.of("NEW_PROVIDER", "deepseek", "NEW_MODEL", "claude-opus-5.5")::get, dir);

        assertThatThrownBy(() -> legacy.defaultSettings("NEW")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> invalid.defaultSettings("NEW"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not run");
    }

    @Test
    void shouldKeepTheOldHintWithoutVault() {
        var config = LlmEnvConfig.of(Map.<String, String>of()::get, dir);

        config.lookup();

        assertThat(config.configHint())
                .startsWith("Set the environment variable or add it to the file ")
                .doesNotContain("Vault");
    }

    @Test
    void shouldRequireSettingsFromTheFormOrTheDefaults() throws IOException {
        writeProperties("DEV_DESK_DEFAULT_PROVIDER=deepseek\nDEV_DESK_DEFAULT_MODEL=deepseek-v4-flash\n");
        var config = LlmEnvConfig.of(name -> null, dir);

        var settings = config.requireSettings("DEV_DESK_DEFAULT", null, null, "high", null);

        assertThat(settings.provider()).isEqualTo(LlmProvider.DEEPSEEK);
        assertThat(settings.effort()).isEqualTo(LlmEffort.HIGH);
    }

    @Test
    void shouldExplainWhatToSetWhenNothingIsConfigured() {
        var config = LlmEnvConfig.of(name -> null, dir);

        assertThatThrownBy(() -> config.requireSettings("DEV_DESK_DEFAULT", null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("DEV_DESK_DEFAULT_PROVIDER and DEV_DESK_DEFAULT_MODEL");
    }
}
