package tungnn.tutor.java.tool.llm;

import java.util.List;
import java.util.Map;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;

public final class LlmCatalogUtils {

    public static final String CLAUDE_CLI = LlmProvider.CLAUDE_CLI.cliName();

    private LlmCatalogUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static Map<String, List<String>> modelKeysByProvider() {
        return LlmProvider.modelKeysByProvider();
    }

    public static Map<String, List<String>> effortKeysByModel() {
        return LlmModel.effortKeysByModel();
    }
}
