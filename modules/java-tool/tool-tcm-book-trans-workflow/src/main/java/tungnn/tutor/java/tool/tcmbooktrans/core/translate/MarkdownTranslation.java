package tungnn.tutor.java.tool.tcmbooktrans.core.translate;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;

public record MarkdownTranslation(
        MarkdownDocument document,
        TranslationStats stats,
        List<String> details,
        List<String> runDetails,
        Map<String, String> artifacts,
        String usage) {

    public MarkdownTranslation {
        Objects.requireNonNull(document, "document must not be null");
        stats = stats == null ? TranslationStats.NONE : stats;
        details = details == null ? List.of() : List.copyOf(details);
        runDetails = runDetails == null ? List.of() : List.copyOf(runDetails);
        artifacts = artifacts == null ? Map.of() : Map.copyOf(artifacts);
    }
}
