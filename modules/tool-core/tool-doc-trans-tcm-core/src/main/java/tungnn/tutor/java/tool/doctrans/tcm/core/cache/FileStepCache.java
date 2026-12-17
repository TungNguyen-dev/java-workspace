package tungnn.tutor.java.tool.doctrans.tcm.core.cache;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;
import tungnn.tutor.java.jackson.JsonException;
import tungnn.tutor.java.jackson.JsonUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;

public final class FileStepCache implements StepCache {

    private static final Logger LOGGER = LoggerFactory.getLogger(FileStepCache.class);
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final Path directory;

    public FileStepCache(Path directory) {
        this.directory = Objects.requireNonNull(directory, "directory must not be null");
    }

    @Override
    public Optional<CachedStep> find(StepId step, String key) {
        var file = fileOf(step, key);
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            return Optional.of(JsonUtils.readFromFile(MAPPER, file, CachedStep.class));
        } catch (JsonException e) {
            LOGGER.warn("Ignoring the unreadable step cache file {}: {}", file, e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void save(StepId step, String key, CachedStep entry) {
        var file = fileOf(step, key);
        try {
            JsonUtils.writeToFile(MAPPER, file, entry);
        } catch (JsonException e) {
            LOGGER.warn("Could not write the step cache file {}: {}", file, e.getMessage());
        }
    }

    @Override
    public void evict(StepId step, String key) {
        var file = fileOf(step, key);
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            LOGGER.warn("Could not delete the step cache file {}: {}", file, e.getMessage());
        }
    }

    private Path fileOf(StepId step, String key) {
        return directory.resolve(step.cliName()).resolve(key + ".json");
    }
}
