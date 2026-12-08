package tungnn.tutor.java.tool.tcmbooktrans.core.translate;

import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownDocumentUtils;
import java.nio.file.Path;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;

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
