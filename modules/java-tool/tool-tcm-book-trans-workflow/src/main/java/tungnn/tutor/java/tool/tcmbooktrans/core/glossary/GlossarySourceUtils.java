package tungnn.tutor.java.tool.tcmbooktrans.core.glossary;

import java.util.List;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;

public final class GlossarySourceUtils {

    private GlossarySourceUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static GlossarySource forTarget(LanguageCode target, GlossarySource userSource) {
        if (target != LanguageCode.VI) {
            return userSource;
        }
        if (userSource == null) {
            return ClasspathGlossarySource.defaults();
        }
        return new CompositeGlossarySource(List.of(ClasspathGlossarySource.defaults(), userSource));
    }
}
