package tungnn.tutor.java.tool.hub.plugin.docstrans;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationContext;
import tungnn.tutor.java.tool.doctrans.core.TranslationProfile;
import tungnn.tutor.java.tool.doctrans.core.cache.CsvFileTranslationCache;
import tungnn.tutor.java.tool.doctrans.core.cache.TranslationCache;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolException;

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
                : Path.of(System.getProperty("java.io.tmpdir"), "docs-trans");
    }

    static TranslationCache memory(ToolContext ctx) {
        Path dir = dataDir(ctx).resolve("memory").toAbsolutePath().normalize();
        return MEMORIES.computeIfAbsent(dir, CsvFileTranslationCache::new);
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

    static TranslationContext instructionsContext(Object value) {
        var text = str(value);
        return text == null || text.isBlank()
                ? null
                : TranslationContext.of(new TranslationProfile("adhoc", List.of(text)));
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
