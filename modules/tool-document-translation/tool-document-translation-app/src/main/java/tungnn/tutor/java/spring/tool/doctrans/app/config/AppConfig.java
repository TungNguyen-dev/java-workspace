package tungnn.tutor.java.spring.tool.doctrans.app.config;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tungnn.tutor.java.ai.util.LlmClientUtils;
import tungnn.tutor.java.tool.doctrans.core.cache.CsvFileTranslationCache;
import tungnn.tutor.java.tool.doctrans.core.cache.TranslationCache;
import tungnn.tutor.java.tool.doctrans.core.translator.text.BatchOverride;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.text.impl.DummyTextTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.text.impl.LlmTextTranslator;
import tungnn.tutor.java.tool.doctrans.service.TranslationService;

@Configuration
public class AppConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger(AppConfig.class);

    @Autowired
    private DocTransConfig docTransConfig;

    @Autowired
    private TranslatorConfig translatorConfig;

    @Bean
    public TextTranslator textTranslator() {
        if (translatorConfig.isDummy()) {
            return new DummyTextTranslator();
        }
        var properties = translatorConfig.llmClientProperties();
        LOGGER.info("Using LLM text translator: {}", properties);
        var llmClient = LlmClientUtils.create(properties);
        var settings = translatorConfig.llmSettings();
        var prompts = LlmTextTranslator.Prompts.load(translatorConfig.promptPath(), translatorConfig.prompt());
        return LlmTextTranslator.create(llmClient, settings.maxConcurrency(), prompts);
    }

    private BatchOverride batchOverride() {
        if (translatorConfig.isDummy()) {
            return BatchOverride.NONE;
        }
        var settings = translatorConfig.llmSettings();
        return new BatchOverride(settings.maxBatchUnits(), settings.maxBatchChars());
    }

    @Bean
    public TranslationCache textTranslationCache() {
        return new CsvFileTranslationCache(docTransConfig.memoryDir());
    }

    @Bean
    public TranslationService translationService(TextTranslator textTranslator, TranslationCache textTranslationCache) {
        return TranslationService.create(textTranslator, textTranslationCache, batchOverride());
    }

    @Bean(destroyMethod = "shutdown")
    public ExecutorService translationJobExecutor() {
        return Executors.newFixedThreadPool(docTransConfig.workerThreads());
    }
}
