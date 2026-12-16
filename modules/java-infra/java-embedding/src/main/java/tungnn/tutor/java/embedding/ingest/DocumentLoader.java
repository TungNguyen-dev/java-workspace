package tungnn.tutor.java.embedding.ingest;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.reader.markdown.MarkdownDocumentReader;
import org.springframework.ai.reader.markdown.config.MarkdownDocumentReaderConfig;
import org.springframework.core.io.FileSystemResource;
import tungnn.tutor.java.infra.document.ingestion.TikaUtils;

public final class DocumentLoader {
    public static final String SOURCE = "source";
    public static final String FILE_NAME = "fileName";
    public static final String INGESTED_AT = "ingestedAt";

    public List<Document> load(Path file) {
        var absolute = file.toAbsolutePath().normalize();
        var name = absolute.getFileName().toString();
        var extension =
                name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        var resource = new FileSystemResource(absolute);
        var documents = switch (extension) {
            case "md", "markdown" ->
                new MarkdownDocumentReader(resource, MarkdownDocumentReaderConfig.defaultConfig()).get();
            case "txt" -> new TextReader(resource).get();
            default -> List.of(new Document(TikaUtils.extractContent(absolute)));
        };
        var ingestedAt = Instant.now().toString();
        return documents.stream()
                .filter(d -> d.getText() != null && !d.getText().isBlank())
                .map(d -> {
                    var metadata = new java.util.HashMap<>(d.getMetadata());
                    metadata.put(SOURCE, absolute.toString());
                    metadata.put(FILE_NAME, name);
                    metadata.put(INGESTED_AT, ingestedAt);
                    return Document.builder()
                            .text(d.getText())
                            .metadata(metadata)
                            .build();
                })
                .toList();
    }

    public static String sourceOf(Path file) {
        return file.toAbsolutePath().normalize().toString();
    }
}
