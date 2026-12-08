package tungnn.tutor.java.tool.meddoctrans.service;

import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import tungnn.tutor.java.ai.chat.cache.CacheMode;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.meddoctrans.core.Step;
import tungnn.tutor.java.tool.meddoctrans.core.TranslateEngine;
import tungnn.tutor.java.tool.meddoctrans.core.glossary.GlossarySource;

public record MedDocTranslationRequest(
        Path source,
        LanguageCode targetLanguage,
        Path outputDir,
        Set<Step> steps,
        GlossarySource glossarySource,
        CacheMode cacheMode,
        Path cacheDir,
        TranslateEngine translateEngine) {

    public static final String DEFAULT_CACHE_DIR = ".cache";

    public MedDocTranslationRequest(Path source, LanguageCode targetLanguage, Path outputDir, Set<Step> steps) {
        this(source, targetLanguage, outputDir, steps, null);
    }

    public MedDocTranslationRequest(
            Path source,
            LanguageCode targetLanguage,
            Path outputDir,
            Set<Step> steps,
            GlossarySource glossarySource) {
        this(source, targetLanguage, outputDir, steps, glossarySource, null, null);
    }

    public MedDocTranslationRequest(
            Path source,
            LanguageCode targetLanguage,
            Path outputDir,
            Set<Step> steps,
            GlossarySource glossarySource,
            CacheMode cacheMode,
            Path cacheDir) {
        this(source, targetLanguage, outputDir, steps, glossarySource, cacheMode, cacheDir, null);
    }

    public MedDocTranslationRequest {
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(outputDir, "outputDir must not be null");
        targetLanguage = Objects.requireNonNullElse(targetLanguage, LanguageCode.VI);
        var selected = EnumSet.noneOf(Step.class);
        selected.addAll(steps == null ? Step.all() : steps);
        if (selected.isEmpty()) {
            throw new IllegalArgumentException("steps must not be empty");
        }
        steps = selected;
        cacheMode = Objects.requireNonNullElse(cacheMode, CacheMode.ON);
        cacheDir = cacheDir == null ? outputDir.resolve(DEFAULT_CACHE_DIR) : cacheDir;
        translateEngine = Objects.requireNonNullElse(translateEngine, TranslateEngine.LLM);
    }

    public MedDocTranslationRequest withSource(Path newSource) {
        return new MedDocTranslationRequest(
                newSource, targetLanguage, outputDir, steps, glossarySource, cacheMode, cacheDir, translateEngine);
    }

    public MedDocTranslationRequest withOutputDir(Path directory) {
        return new MedDocTranslationRequest(
                source, targetLanguage, directory, steps, glossarySource, cacheMode, cacheDir, translateEngine);
    }

    public MedDocTranslationRequest withSteps(Set<Step> newSteps) {
        return new MedDocTranslationRequest(
                source, targetLanguage, outputDir, newSteps, glossarySource, cacheMode, cacheDir, translateEngine);
    }

    public MedDocTranslationRequest withCache(CacheMode mode, Path directory) {
        return new MedDocTranslationRequest(
                source, targetLanguage, outputDir, steps, glossarySource, mode, directory, translateEngine);
    }

    public MedDocTranslationRequest withTranslateEngine(TranslateEngine engine) {
        return new MedDocTranslationRequest(
                source, targetLanguage, outputDir, steps, glossarySource, cacheMode, cacheDir, engine);
    }

    public boolean usesClaudeSkill() {
        return translateEngine == TranslateEngine.CLAUDE_SKILL && runs(Step.TRANSLATE);
    }

    public boolean usesClaudeSession() {
        return translateEngine == TranslateEngine.CLAUDE_SESSION && runs(Step.TRANSLATE);
    }

    public boolean runs(Step step) {
        return steps.contains(step);
    }
}
