package tungnn.tutor.java.tool.doctrans.tcm.service;

import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import tungnn.tutor.java.ai.advisor.cache.CacheMode;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.TranslationEngine;
import tungnn.tutor.java.tool.doctrans.tcm.core.glossary.GlossarySource;
import tungnn.tutor.java.tool.llm.LlmCacheMode;

public record TcmTranslationRequest(
        Path source,
        LanguageCode targetLanguage,
        Path outputDir,
        Set<StepId> steps,
        GlossarySource glossarySource,
        CacheMode cacheMode,
        Path cacheDir,
        TranslationEngine translateEngine) {

    public static final String DEFAULT_CACHE_DIR = ".cache";

    public TcmTranslationRequest(Path source, LanguageCode targetLanguage, Path outputDir, Set<StepId> steps) {
        this(source, targetLanguage, outputDir, steps, null);
    }

    public TcmTranslationRequest(
            Path source,
            LanguageCode targetLanguage,
            Path outputDir,
            Set<StepId> steps,
            GlossarySource glossarySource) {
        this(source, targetLanguage, outputDir, steps, glossarySource, null, null);
    }

    public TcmTranslationRequest(
            Path source,
            LanguageCode targetLanguage,
            Path outputDir,
            Set<StepId> steps,
            GlossarySource glossarySource,
            CacheMode cacheMode,
            Path cacheDir) {
        this(source, targetLanguage, outputDir, steps, glossarySource, cacheMode, cacheDir, null);
    }

    public TcmTranslationRequest {
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(outputDir, "outputDir must not be null");
        targetLanguage = Objects.requireNonNullElse(targetLanguage, LanguageCode.VI);
        var selected = EnumSet.noneOf(StepId.class);
        selected.addAll(steps == null ? StepId.all() : steps);
        if (selected.isEmpty()) {
            throw new IllegalArgumentException("steps must not be empty");
        }
        steps = selected;
        cacheMode = Objects.requireNonNullElse(cacheMode, CacheMode.ON);
        cacheDir = cacheDir == null ? outputDir.resolve(DEFAULT_CACHE_DIR) : cacheDir;
        translateEngine = Objects.requireNonNullElse(translateEngine, TranslationEngine.LLM);
    }

    public TcmTranslationRequest withSource(Path newSource) {
        return new TcmTranslationRequest(
                newSource, targetLanguage, outputDir, steps, glossarySource, cacheMode, cacheDir, translateEngine);
    }

    public TcmTranslationRequest withOutputDir(Path directory) {
        return new TcmTranslationRequest(
                source, targetLanguage, directory, steps, glossarySource, cacheMode, cacheDir, translateEngine);
    }

    public TcmTranslationRequest withSteps(Set<StepId> newSteps) {
        return new TcmTranslationRequest(
                source, targetLanguage, outputDir, newSteps, glossarySource, cacheMode, cacheDir, translateEngine);
    }

    public TcmTranslationRequest withGlossarySource(GlossarySource newGlossarySource) {
        return new TcmTranslationRequest(
                source, targetLanguage, outputDir, steps, newGlossarySource, cacheMode, cacheDir, translateEngine);
    }

    public TcmTranslationRequest withCache(LlmCacheMode mode, Path directory) {
        return withCache(mode.toCacheMode(), directory);
    }

    public TcmTranslationRequest withCache(CacheMode mode, Path directory) {
        return new TcmTranslationRequest(
                source, targetLanguage, outputDir, steps, glossarySource, mode, directory, translateEngine);
    }

    public TcmTranslationRequest withTranslationEngine(TranslationEngine engine) {
        return new TcmTranslationRequest(
                source, targetLanguage, outputDir, steps, glossarySource, cacheMode, cacheDir, engine);
    }

    public boolean usesClaudeSkill() {
        return translateEngine == TranslationEngine.CLAUDE_SKILL && runs(StepId.TRANSLATE);
    }

    public boolean usesClaudeSession() {
        return translateEngine == TranslationEngine.CLAUDE_SESSION && runs(StepId.TRANSLATE);
    }

    public boolean runs(StepId step) {
        return steps.contains(step);
    }
}
