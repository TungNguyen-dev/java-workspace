package tungnn.tutor.java.tool.tcmbooktrans.core.translate;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownDocumentUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslator;

public interface TcmBookTranslator extends DocumentTranslator {

    String cacheKey(LanguageCode target, Glossary glossary, MarkdownDocument chineseSource);

    default MarkdownDocument readTranslation(Path translated) throws IOException {
        return MarkdownDocumentUtils.readDocumentWithoutLists(translated);
    }

    default boolean keepsWorkFiles() {
        return false;
    }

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
