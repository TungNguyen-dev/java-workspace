package tungnn.tutor.java.embedding.search;

import java.util.Map;
import org.springframework.ai.document.Document;

public record SearchHit(String content, Double score, Map<String, Object> metadata) {
    public static SearchHit from(Document document) {
        return new SearchHit(document.getText(), document.getScore(), document.getMetadata());
    }

    public String source() {
        var source = metadata.get("source");
        return source == null ? null : source.toString();
    }
}
