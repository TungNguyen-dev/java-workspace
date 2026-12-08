package tungnn.tutor.java.tool.doctrans.core.cache;

import java.util.Optional;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;

public interface TranslationCache {

    Optional<String> find(LanguageCode targetLanguage, String sourceText);

    void save(LanguageCode targetLanguage, String sourceText, String translation);

    TranslationCache forProfile(String profile);
}
