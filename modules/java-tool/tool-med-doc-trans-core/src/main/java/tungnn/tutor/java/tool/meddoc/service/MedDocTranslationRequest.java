package tungnn.tutor.java.tool.meddoc.service;

import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import tungnn.tutor.java.ai.chat.cache.CacheMode;
import tungnn.tutor.java.tool.doctrans.core.text.LanguageCode;
import tungnn.tutor.java.tool.meddoc.core.Step;
import tungnn.tutor.java.tool.meddoc.core.glossary.GlossarySource;

public record MedDocTranslationRequest(
        Path source,
        LanguageCode targetLanguage,
        Path outputDir,
        Set<Step> steps,
        GlossarySource glossarySource,
        CacheMode cacheMode,
        Path cacheDir) {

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
    }

    public MedDocTranslationRequest withSteps(Set<Step> newSteps) {
        return new MedDocTranslationRequest(
                source, targetLanguage, outputDir, newSteps, glossarySource, cacheMode, cacheDir);
    }

    public MedDocTranslationRequest withCache(CacheMode mode, Path directory) {
        return new MedDocTranslationRequest(
                source, targetLanguage, outputDir, steps, glossarySource, mode, directory);
    }

    public boolean runs(Step step) {
        return steps.contains(step);
    }
}
