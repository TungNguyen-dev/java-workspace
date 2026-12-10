package tungnn.tutor.java.ai.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

public final class LlmEnvConfig {

    public static final String CONFIG_FILE = "llm.properties";

    public static final List<String> PROVIDERS = List.of(
            "deepseek",
            "google-genai",
            "openai",
            "anthropic",
            "mistral-ai",
            "groq",
            "openrouter",
            "hugging-face",
            "ollama-openai",
            "ollama",
            "lm-studio",
            "claude-cli");

    private final List<Path> configFiles;
    private final UnaryOperator<String> environment;
    private final VaultSecretSource vault;
    private volatile String vaultError;

    private LlmEnvConfig(List<Path> configFiles, UnaryOperator<String> environment) {
        this.configFiles = configFiles;
        this.environment = environment;
        // Vault settings come from the real environment only, never from a secret source they would unlock
        this.vault = VaultSecretSource.fromEnvironment(environment);
    }

    public static LlmEnvConfig of(Path... configDirs) {
        return of(System::getenv, configDirs);
    }

    static LlmEnvConfig of(UnaryOperator<String> environment, Path... configDirs) {
        var files = new ArrayList<Path>();
        for (var dir : configDirs) {
            if (dir != null) {
                files.add(dir.resolve(CONFIG_FILE));
            }
        }
        return new LlmEnvConfig(List.copyOf(files), environment);
    }

    public UnaryOperator<String> lookup() {
        var loaded = configFiles.stream().map(LlmEnvConfig::load).toList();
        var secrets = vaultSecrets();
        return key -> {
            if (key == null) {
                return null;
            }
            var value = blankToNull(environment.apply(key));
            if (value == null) {
                value = blankToNull(secrets.get(key));
            }
            for (int i = 0; value == null && i < loaded.size(); i++) {
                value = blankToNull(loaded.get(i).getProperty(key));
            }
            return value;
        };
    }

    public String defaultProvider(String defaultProviderKey) {
        var lookup = lookup();
        var configured = lookup.apply(defaultProviderKey);
        if (configured != null && PROVIDERS.contains(configured.toLowerCase(Locale.ROOT))) {
            return configured.toLowerCase(Locale.ROOT);
        }
        for (var provider : PROVIDERS) {
            var keyEnv = LlmProvider.from(provider).apiKeyEnv();
            if (keyEnv.isPresent() && lookup.apply(keyEnv.get()) != null) {
                return provider;
            }
        }
        return PROVIDERS.getFirst();
    }

    public String configHint() {
        var hint = "Set the environment variable"
                + (vault == null ? "" : ", store it in Vault at " + vault.address())
                + " or add it to the file "
                + configFiles.stream()
                        .map(file -> file.toAbsolutePath().toString())
                        .collect(Collectors.joining(" or "));
        var error = vaultError;
        return error == null ? hint : hint + " (Vault read failed: " + error + ")";
    }

    private Map<String, String> vaultSecrets() {
        if (vault == null) {
            return Map.of();
        }
        // fail open: an unreachable Vault falls back to the files, and configHint explains why a key is missing
        var fetched = vault.fetch();
        vaultError = fetched.error();
        return fetched.values();
    }

    private static Properties load(Path file) {
        var properties = new Properties();
        if (Files.isRegularFile(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                properties.load(reader);
            } catch (IOException ignored) {
                // an unreadable config file counts as absent
            }
        }
        return properties;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
