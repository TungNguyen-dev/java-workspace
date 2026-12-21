package tungnn.tutor.java.tool.doctrans.core.translator;

import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.skill.LlmSkillUtils;
import tungnn.tutor.java.tool.doctrans.core.translator.document.impl.ClaudeSkillDocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.text.impl.LlmTextTranslator;
import tungnn.tutor.java.tool.llm.LlmChoice;

public final class LlmTranslatorUtils {

    private LlmTranslatorUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    // the client is built here and the translator later, so callers can report their failures apart
    public static BiFunction<Integer, LlmTextTranslator.Prompts, TextTranslator> textTranslator(
            LlmChoice choice, UnaryOperator<String> env) {
        var client = LlmClientUtils.create(choice.toSettings(), env);
        return (concurrency, prompts) -> LlmTextTranslator.create(client, concurrency, prompts);
    }

    public static ClaudeSkillDocumentTranslator skillTranslator(
            LlmChoice choice, UnaryOperator<String> env, String envPrefix, String defaultSkill, String skill) {
        var client = LlmSkillUtils.create(choice.toSettings(), env, envPrefix);
        return ClaudeSkillDocumentTranslator.create(env, envPrefix, null, defaultSkill, skill, client);
    }
}
