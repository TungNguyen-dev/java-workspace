package tungnn.tutor.java.tool.hub.plugin.doctrans;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationOptions;
import tungnn.tutor.java.tool.doctrans.core.cache.CsvFileTranslationCache;
import tungnn.tutor.java.tool.doctrans.core.cache.TranslationCache;
import tungnn.tutor.java.tool.hub.api.LlmParamUtils;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.llm.LlmCatalogUtils;

final class TransSupport {
    static final String LANGUAGE_TYPE;
    static final String INSTRUCTIONS_NOTE = "Extra instructions applied (translation memory skipped)";
    private static final Map<Path, TranslationCache> MEMORIES = new ConcurrentHashMap<>();

    static {
        StringBuilder sb = new StringBuilder("enum:");
        for (LanguageCode c : LanguageCode.values()) {
            if (sb.length() > 5) sb.append('|');
            sb.append(c.name());
        }
        LANGUAGE_TYPE = sb.toString();
    }

    private TransSupport() {}

    static <T> T withPluginClassLoader(Task<T> task) throws ToolException {
        Thread t = Thread.currentThread();
        ClassLoader previous = t.getContextClassLoader();
        t.setContextClassLoader(TransSupport.class.getClassLoader());
        try {
            return task.run();
        } catch (ToolException e) {
            throw e;
        } catch (Exception e) {
            throw new ToolException("Translation failed: " + rootMessage(e), e);
        } catch (LinkageError e) {
            throw new ToolException("Library compatibility error in plugin: " + rootMessage(e), e);
        } finally {
            t.setContextClassLoader(previous);
        }
    }

    static Path dataDir(ToolContext ctx) {
        return ctx != null && ctx.dataDir() != null
                ? ctx.dataDir()
                : Path.of(System.getProperty("java.io.tmpdir"), "doc-trans");
    }

    static TranslationCache memory(ToolContext ctx) {
        Path dir = dataDir(ctx).resolve("memory").toAbsolutePath().normalize();
        return MEMORIES.computeIfAbsent(dir, CsvFileTranslationCache::new);
    }

    static List<ParamSpec> llmParams(TranslatorFactory f, boolean withSkill) {
        var provider = f.defaultProvider();
        var defaultModel = TranslatorFactory.DUMMY.equals(provider) ? null : f.defaultModelKey();
        var specs = new ArrayList<>(LlmParamUtils.specs(
                "",
                "LLM",
                true,
                TranslatorFactory.providerModels(),
                LlmCatalogUtils.effortKeysByModel(),
                provider,
                defaultModel,
                null));
        var first = specs.getFirst();
        specs.set(
                0,
                new ParamSpec(
                        first.name(),
                        first.type(),
                        true,
                        first.description(),
                        first.defaultValue(),
                        withSkill ? TranslatorFactory.DOCUMENT_MODEL_HINT : TranslatorFactory.MODEL_HINT,
                        first.group()));
        var model = specs.get(1);
        specs.set(
                1,
                new ParamSpec(
                                model.name(),
                                model.type(),
                                false,
                                model.description(),
                                model.defaultValue(),
                                "Needed for every provider except dummy",
                                model.group())
                        .withOptionsBy(model.optionsBy(), model.optionsByValue()));
        if (withSkill) {
            specs.add(new ParamSpec(
                            TranslatorFactory.SKILL_PARAM,
                            "string",
                            false,
                            "Skill name",
                            null,
                            "Name of an installed Claude Code skill, e.g. "
                                    + TranslatorFactory.DEFAULT_SKILL
                                    + ". Empty = no skill")
                    .withVisibleWhen("provider=" + LlmCatalogUtils.CLAUDE_CLI));
        }
        return specs;
    }

    static ParamSpec instructionsParam() {
        return new ParamSpec(
                "instructions",
                "text",
                false,
                "Extra instructions",
                null,
                "Added to the system prompt for this run only. The translation memory is not used.",
                ParamSpec.ADVANCED);
    }

    static TranslationOptions options(Object instructions) {
        var text = str(instructions);
        return text == null ? TranslationOptions.NONE : TranslationOptions.of(List.of(text));
    }

    static LanguageCode language(Object value) throws ToolException {
        try {
            return LanguageCode.valueOf(String.valueOf(value).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ToolException("Unsupported language: " + value);
        }
    }

    static String str(Object value) {
        return value == null ? null : value.toString();
    }

    static void deleteRecursively(Path dir) {
        if (dir == null || !Files.exists(dir)) return;
        try (var s = Files.walk(dir)) {
            s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
        }
    }

    static String rootMessage(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();
        String msg = root.getMessage();
        return root.getClass().getSimpleName() + (msg == null ? "" : ": " + msg);
    }

    @FunctionalInterface
    interface Task<T> {
        T run() throws Exception;
    }
}
