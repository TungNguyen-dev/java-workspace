package tungnn.tutor.java.ai.advisor.cache;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FileChatCache implements ChatCache {

    private static final Logger LOGGER = LoggerFactory.getLogger(FileChatCache.class);

    private final Path directory;

    public FileChatCache(Path directory) {
        this.directory = Objects.requireNonNull(directory, "directory must not be null");
    }

    @Override
    public Optional<String> find(String namespace, String key) {
        var file = fileOf(namespace, key);
        try {
            return Optional.of(Files.readString(file, StandardCharsets.UTF_8));
        } catch (NoSuchFileException e) {
            return Optional.empty();
        } catch (IOException e) {
            LOGGER.warn("Could not read the cache file {}: {}", file, e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void save(String namespace, String key, String answer) {
        var file = fileOf(namespace, key);
        Path temp = null;
        try {
            Files.createDirectories(file.getParent());
            temp = Files.createTempFile(file.getParent(), key, ".tmp");
            Files.writeString(temp, answer, StandardCharsets.UTF_8);
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            // a broken cache must never fail the run that produced the answer
            LOGGER.warn("Could not write the cache file {}: {}", file, e.getMessage());
        } finally {
            if (temp != null) {
                temp.toFile().delete();
            }
        }
    }

    @Override
    public void evict(String namespace, String key) {
        var file = fileOf(namespace, key);
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            LOGGER.warn("Could not delete the cache file {}: {}", file, e.getMessage());
        }
    }

    private Path fileOf(String namespace, String key) {
        var root = directory.toAbsolutePath().normalize();
        var file = root.resolve(namespace)
                .resolve(key.substring(0, 2))
                .resolve(key + ".txt")
                .normalize();
        if (!file.startsWith(root)) {
            throw new IllegalArgumentException("Invalid cache namespace: " + namespace);
        }
        return file;
    }
}
