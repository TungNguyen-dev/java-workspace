package tungnn.tutor.java.tool.doctrans.core.markdown;

import java.nio.file.Path;
import java.util.Objects;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationContext;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;

public record MarkdownTranslationRequest(
        MarkdownDocument source,
        LanguageCode target,
        TranslationContext context,
        Glossary glossary,
        MarkdownDocument chineseSource,
        Path workDir) {

    public MarkdownTranslationRequest {
        Objects.requireNonNull(target, "target must not be null");
    }

    public static MarkdownTranslationRequest of(MarkdownDocument source, LanguageCode target) {
        return new MarkdownTranslationRequest(source, target, null, null, null, null);
    }
}
