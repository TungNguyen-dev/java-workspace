package tungnn.tutor.java.tool.doctrans.tcm.core.glossary;

import java.nio.file.Path;
import java.util.List;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;

public final class GlossarySourceUtils {

    public static final String ENV_GLOSSARY_DIR = "TCM_GLOSSARY_DIR";

    private GlossarySourceUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static Path glossaryDir(UnaryOperator<String> env) {
        var value = env.apply(ENV_GLOSSARY_DIR);
        return value == null || value.isBlank() ? null : Path.of(value.strip());
    }

    public static GlossarySource userSource(Path glossaryDir, GlossarySource fileSource) {
        if (glossaryDir == null) {
            return fileSource;
        }
        var directorySource = new DirectoryGlossarySource(glossaryDir);
        return fileSource == null ? directorySource : new CompositeGlossarySource(List.of(directorySource, fileSource));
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
