package tungnn.tutor.java.tool.doctrans.core.cache;

import java.util.Optional;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationOptions;

public interface TranslationCache {

    Optional<String> find(LanguageCode targetLanguage, String sourceText);

    void save(LanguageCode targetLanguage, String sourceText, String translation);

    TranslationCache forProfile(String profile);

    default TranslationCache scopedTo(TranslationOptions options) {
        if (options == null) {
            return forProfile(null);
        }
        // unnamed instructions have no memory of their own and must not pollute the shared one
        if (options.profile() == null && !options.instructions().isEmpty()) {
            return NoOpTranslationCache.INSTANCE;
        }
        return forProfile(options.profile());
    }
}
