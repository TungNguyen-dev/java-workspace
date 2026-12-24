package tungnn.tutor.java.ai.config.source;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import tungnn.tutor.java.ai.config.LlmSettings;

public final class LlmEnvConfig {
    public static final String CONFIG_FILE = "llm.properties";

    private final List<Path> configFiles;
    private final UnaryOperator<String> environment;
    private final VaultSecretSource vault;
    private volatile String vaultError;

    private LlmEnvConfig(List<Path> configFiles, UnaryOperator<String> environment) {
        this.configFiles = configFiles;
        this.environment = environment;
        // Vault settings come from the real environment only, never from a secret source they would
        // unlock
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

    public LlmSettings defaultSettings(String prefix) {
        return LlmSettings.fromEnv(lookup(), prefix);
    }

    public LlmSettings defaultSettingsOrNull(String prefix) {
        try {
            return defaultSettings(prefix);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public LlmSettings requireSettings(
            String defaultPrefix, String provider, String model, String effort, String temperature) {
        var settings = LlmSettings.resolve(provider, model, effort, temperature, defaultSettingsOrNull(defaultPrefix));
        if (settings == null) {
            throw new IllegalArgumentException("Choose an LLM provider and model, or set "
                    + defaultPrefix
                    + "_PROVIDER and "
                    + defaultPrefix
                    + "_MODEL. "
                    + configHint());
        }
        return settings;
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
        // fail open: an unreachable Vault falls back to the files, and configHint explains why a key is
        // missing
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
