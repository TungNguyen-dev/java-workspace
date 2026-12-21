package tungnn.tutor.java.tool.textcorrection;

import java.nio.file.Path;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.advisor.cache.ChatCacheAdvisor;
import tungnn.tutor.java.ai.advisor.cache.FileChatCache;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.LlmChatUtils;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.tool.llm.LlmCacheMode;
import tungnn.tutor.java.tool.llm.LlmChoice;

public final class TextCorrectionService {

    private final BiFunction<LlmSettings, UnaryOperator<String>, ConfiguredChat> chatFactory;

    public TextCorrectionService() {
        this(LlmChatUtils::create);
    }

    public TextCorrectionService(BiFunction<LlmSettings, UnaryOperator<String>, ConfiguredChat> chatFactory) {
        this.chatFactory = chatFactory;
    }

    public MarkdownTextCorrector open(
            LlmChoice choice,
            UnaryOperator<String> env,
            CorrectionProfile profile,
            LlmCacheMode cache,
            Path cacheDir) {
        var settings = choice.toSettings();
        var configured = chatFactory.apply(settings, env);
        var concurrency = configured.maxConcurrency() == null
                ? MarkdownTextCorrector.DEFAULT_CONCURRENCY
                : configured.maxConcurrency();
        return new MarkdownTextCorrector(
                cached(configured, settings, env, profile, cache, cacheDir), profile, concurrency);
    }

    private static TextChat cached(
            ConfiguredChat configured,
            LlmSettings settings,
            UnaryOperator<String> env,
            CorrectionProfile profile,
            LlmCacheMode cache,
            Path cacheDir) {
        if (cacheDir == null || cache == LlmCacheMode.OFF || configured.label() == null) {
            return configured.chat();
        }
        return configured
                .withAdvisors(new ChatCacheAdvisor(
                        new FileChatCache(cacheDir),
                        cache.toCacheMode(),
                        "text-correct/" + profile.name(),
                        settings + "|" + configured.label() + "|" + LlmChatUtils.endpointOf(settings, env)))
                .chat();
    }
}
