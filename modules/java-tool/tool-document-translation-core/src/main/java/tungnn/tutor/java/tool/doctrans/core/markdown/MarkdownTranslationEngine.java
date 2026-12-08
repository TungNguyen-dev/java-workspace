package tungnn.tutor.java.tool.doctrans.core.markdown;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

public interface MarkdownTranslationEngine {

    MarkdownTranslation translate(MarkdownTranslationRequest request) throws IOException;

    String cacheKey(MarkdownTranslationRequest request);

    default Optional<String> modelKey() {
        return Optional.empty();
    }

    default String description() {
        return "";
    }

    default List<String> runDetailPrefixes() {
        return List.of();
    }
}
