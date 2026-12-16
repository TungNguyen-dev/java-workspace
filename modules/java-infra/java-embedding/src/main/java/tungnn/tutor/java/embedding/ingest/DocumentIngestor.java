package tungnn.tutor.java.embedding.ingest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import tungnn.tutor.java.embedding.config.ChunkingProperties;
import tungnn.tutor.java.embedding.factory.VectorIndex;

public final class DocumentIngestor {
    private static final Logger LOGGER = LoggerFactory.getLogger(DocumentIngestor.class);
    private static final Set<String> SKIPPED_EXTENSIONS = Set.of("jar", "class", "png", "jpg", "jpeg", "gif", "zip");
    private static final int BATCH_SIZE = 50;

    private final VectorIndex index;
    private final DocumentLoader loader;
    private final TokenTextSplitter splitter;

    public DocumentIngestor(VectorIndex index, DocumentLoader loader, ChunkingProperties chunking) {
        this.index = Objects.requireNonNull(index, "index must not be null");
        this.loader = Objects.requireNonNull(loader, "loader must not be null");
        this.splitter = TokenTextSplitter.builder()
                .withChunkSize(chunking.chunkSize())
                .withMinChunkSizeChars(chunking.minChunkSizeChars())
                .withMinChunkLengthToEmbed(chunking.minChunkLengthToEmbed())
                .withMaxNumChunks(chunking.maxNumChunks())
                .build();
    }

    public IngestResult ingest(Path fileOrDirectory) {
        if (!Files.exists(fileOrDirectory)) {
            throw new IllegalArgumentException("Path does not exist: " + fileOrDirectory);
        }
        int files = 0;
        int chunks = 0;
        int skipped = 0;
        for (var file : listFiles(fileOrDirectory)) {
            if (isSkipped(file)) {
                skipped++;
                continue;
            }
            List<Document> fileChunks;
            try {
                fileChunks = splitter.apply(loader.load(file));
            } catch (RuntimeException e) {
                LOGGER.warn("Skipping unreadable {}: {}", file, e.getMessage());
                skipped++;
                continue;
            }
            // Store failures propagate: swallowing them would leave a half-replaced file in the index
            replace(file, fileChunks);
            if (fileChunks.isEmpty()) {
                skipped++;
            } else {
                files++;
                chunks += fileChunks.size();
            }
        }
        return new IngestResult(files, chunks, skipped);
    }

    private void replace(Path file, List<Document> chunks) {
        index.cleaner().deleteBySource(DocumentLoader.sourceOf(file));
        for (int from = 0; from < chunks.size(); from += BATCH_SIZE) {
            List<Document> batch = chunks.subList(from, Math.min(from + BATCH_SIZE, chunks.size()));
            index.store().add(batch);
        }
    }

    private static boolean isSkipped(Path file) {
        var name = file.getFileName().toString();
        var dot = name.lastIndexOf('.');
        return name.startsWith(".")
                || dot >= 0
                        && SKIPPED_EXTENSIONS.contains(name.substring(dot + 1).toLowerCase(java.util.Locale.ROOT));
    }

    private static List<Path> listFiles(Path root) {
        if (Files.isRegularFile(root)) {
            return List.of(root);
        }
        try (var stream = Files.walk(root)) {
            return stream.filter(Files::isRegularFile).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot list " + root, e);
        }
    }
}
