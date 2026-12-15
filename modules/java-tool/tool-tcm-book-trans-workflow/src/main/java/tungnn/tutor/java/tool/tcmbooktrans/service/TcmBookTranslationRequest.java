package tungnn.tutor.java.tool.tcmbooktrans.service;

import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import tungnn.tutor.java.ai.chat.cache.CacheMode;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.TranslateEngine;
import tungnn.tutor.java.tool.tcmbooktrans.core.glossary.GlossarySource;

public record TcmBookTranslationRequest(
        Path source,
        LanguageCode targetLanguage,
        Path outputDir,
        Set<Step> steps,
        GlossarySource glossarySource,
        CacheMode cacheMode,
        Path cacheDir,
        TranslateEngine translateEngine) {

    public static final String DEFAULT_CACHE_DIR = ".cache";

    public TcmBookTranslationRequest(Path source, LanguageCode targetLanguage, Path outputDir, Set<Step> steps) {
        this(source, targetLanguage, outputDir, steps, null);
    }

    public TcmBookTranslationRequest(
            Path source,
            LanguageCode targetLanguage,
            Path outputDir,
            Set<Step> steps,
            GlossarySource glossarySource) {
        this(source, targetLanguage, outputDir, steps, glossarySource, null, null);
    }

    public TcmBookTranslationRequest(
            Path source,
            LanguageCode targetLanguage,
            Path outputDir,
            Set<Step> steps,
            GlossarySource glossarySource,
            CacheMode cacheMode,
            Path cacheDir) {
        this(source, targetLanguage, outputDir, steps, glossarySource, cacheMode, cacheDir, null);
    }

    public TcmBookTranslationRequest {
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

    public TcmBookTranslationRequest withSource(Path newSource) {
        return new TcmBookTranslationRequest(
                newSource, targetLanguage, outputDir, steps, glossarySource, cacheMode, cacheDir, translateEngine);
    }

    public TcmBookTranslationRequest withOutputDir(Path directory) {
        return new TcmBookTranslationRequest(
                source, targetLanguage, directory, steps, glossarySource, cacheMode, cacheDir, translateEngine);
    }

    public TcmBookTranslationRequest withSteps(Set<Step> newSteps) {
        return new TcmBookTranslationRequest(
                source, targetLanguage, outputDir, newSteps, glossarySource, cacheMode, cacheDir, translateEngine);
    }

    public TcmBookTranslationRequest withCache(CacheMode mode, Path directory) {
        return new TcmBookTranslationRequest(
                source, targetLanguage, outputDir, steps, glossarySource, mode, directory, translateEngine);
    }

    public TcmBookTranslationRequest withTranslateEngine(TranslateEngine engine) {
        return new TcmBookTranslationRequest(
                source, targetLanguage, outputDir, steps, glossarySource, cacheMode, cacheDir, engine);
    }

    public boolean usesClaudeSkill() {
        return translateEngine == TranslateEngine.CLAUDE_SKILL && runs(Step.TRANSLATE_SEGMENTS);
    }

    public boolean usesClaudeSession() {
        return translateEngine == TranslateEngine.CLAUDE_SESSION && runs(Step.TRANSLATE_SEGMENTS);
    }

    public boolean runs(Step step) {
        return steps.contains(step);
    }
}
