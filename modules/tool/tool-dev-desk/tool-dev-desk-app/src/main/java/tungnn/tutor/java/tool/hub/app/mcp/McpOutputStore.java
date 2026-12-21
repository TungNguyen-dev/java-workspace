package tungnn.tutor.java.tool.hub.app.mcp;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.UUID;
import java.util.stream.Stream;
import tungnn.tutor.java.tool.hub.api.ToolFile;

public class McpOutputStore {
    private static final Duration RETENTION = Duration.ofDays(1);
    private final Path root;

    public McpOutputStore(Path root) {
        this.root = root;
    }

    public String write(ToolFile file) {
        try {
            evictExpired();
            Path dir = Files.createDirectories(root.resolve(UUID.randomUUID().toString()));
            // the name comes from a tool: keep only its last segment so it cannot escape the directory
            Path target = dir.resolve(Path.of(file.filename()).getFileName().toString());
            Files.write(target, file.content());
            return target.toAbsolutePath().toString();
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to write the tool output", e);
        }
    }

    private void evictExpired() throws IOException {
        if (!Files.isDirectory(root)) return;
        long cutoff = System.currentTimeMillis() - RETENTION.toMillis();
        try (Stream<Path> dirs = Files.list(root)) {
            for (Path dir : dirs.filter(Files::isDirectory).toList()) {
                if (Files.getLastModifiedTime(dir).toMillis() < cutoff) deleteRecursively(dir);
            }
        }
    }

    private static void deleteRecursively(Path dir) throws IOException {
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        }
    }
}
