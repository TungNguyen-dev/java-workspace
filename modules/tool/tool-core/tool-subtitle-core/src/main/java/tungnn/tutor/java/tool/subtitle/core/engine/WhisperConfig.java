package tungnn.tutor.java.tool.subtitle.core.engine;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;

public record WhisperConfig(String cliPath, Path model, Integer threads, Duration timeout) {

    public WhisperConfig {
        Objects.requireNonNull(cliPath, "cliPath must not be null");
        Objects.requireNonNull(model, "model must not be null");
        Objects.requireNonNull(timeout, "timeout must not be null");
    }
}
