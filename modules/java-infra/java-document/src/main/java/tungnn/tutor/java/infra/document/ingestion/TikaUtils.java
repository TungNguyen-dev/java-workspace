package tungnn.tutor.java.infra.document.ingestion;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.language.detect.LanguageDetector;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.mime.MediaType;
import org.apache.tika.mime.MimeType;
import org.apache.tika.mime.MimeTypeException;
import org.apache.tika.mime.MimeTypes;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.sax.BodyContentHandler;

public final class TikaUtils {
    public static final String UNKNOWN_LANGUAGE = "unknown";

    private static final Tika TIKA = createTika();
    private static final MimeTypes MIME_TYPES = MimeTypes.getDefaultMimeTypes();

    private static LanguageDetector languageDetector;

    private TikaUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    private static Tika createTika() {
        var tika = new Tika();
        // The default limit of 100,000 characters silently truncates long documents
        tika.setMaxStringLength(-1);
        return tika;
    }

    public static String extractContent(Path path) {
        Objects.requireNonNull(path, "Path must not be null");
        try {
            return TIKA.parseToString(path);
        } catch (IOException | TikaException e) {
            throw new RuntimeException("Failed to extract content from path: " + path, e);
        }
    }

    public static String extractContent(InputStream inputStream) {
        Objects.requireNonNull(inputStream, "InputStream must not be null");
        try {
            return TIKA.parseToString(inputStream);
        } catch (IOException | TikaException e) {
            throw new RuntimeException("Failed to extract content from InputStream", e);
        }
    }

    public static MediaType detectMediaType(Path path) {
        Objects.requireNonNull(path, "Path must not be null");
        try {
            MediaType mediaType = MediaType.parse(TIKA.detect(path));
            return mediaType != null ? mediaType : MediaType.OCTET_STREAM;
        } catch (IOException e) {
            throw new RuntimeException("Failed to detect MIME type for path: " + path, e);
        }
    }

    public static Optional<String> findExtensionByMediaType(MediaType mediaType) {
        if (mediaType == null) {
            return Optional.empty();
        }
        return findExtensionByMimeType(mediaType.toString());
    }

    public static Optional<String> findExtensionByMimeType(String mimeTypeStr) {
        try {
            MimeType mimeType = MIME_TYPES.forName(mimeTypeStr);
            String ext = mimeType.getExtension();
            if (ext == null || ext.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(ext.startsWith(".") ? ext.substring(1) : ext);
        } catch (MimeTypeException e) {
            return Optional.empty();
        }
    }

    public static Metadata extractMetadata(Path path) {
        Objects.requireNonNull(path, "Path must not be null");
        var metadata = new Metadata();
        try (TikaInputStream tis = TikaInputStream.get(path, metadata)) {
            new AutoDetectParser().parse(tis, new BodyContentHandler(-1), metadata, new ParseContext());
            return metadata;
        } catch (Exception e) {
            throw new RuntimeException("Failed to extract metadata from path: " + path, e);
        }
    }

    public static Map<String, String> extractMetadataAsMap(Path path) {
        Metadata metadata = extractMetadata(path);
        return Arrays.stream(metadata.names())
                .collect(Collectors.toMap(name -> name, metadata::get, (existing, replacement) -> existing));
    }

    public static synchronized String detectLanguage(String text) {
        // Tika detectors keep state between addText and detect, so access is serialized
        if (text == null || text.isBlank()) {
            return UNKNOWN_LANGUAGE;
        }
        var result = languageDetector().detect(text);
        // Short or ambiguous text still yields a best guess, which is usually wrong
        if (!result.isReasonablyCertain() || result.getLanguage().isEmpty()) {
            return UNKNOWN_LANGUAGE;
        }
        return result.getLanguage();
    }

    private static LanguageDetector languageDetector() {
        if (languageDetector == null) {
            try {
                languageDetector = LanguageDetector.getDefaultLanguageDetector().loadModels();
            } catch (IOException e) {
                throw new IllegalStateException("Failed to load language detection models", e);
            }
        }
        return languageDetector;
    }
}
