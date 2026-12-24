package tungnn.tutor.java.tool.hub.plugin.doctrans;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.tool.doctrans.core.translator.LlmTranslatorUtils;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentFormat;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.text.BatchOverride;
import tungnn.tutor.java.tool.doctrans.core.translator.text.BatchPolicy;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.text.impl.DummyTextTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.text.impl.LlmTextTranslator;
import tungnn.tutor.java.tool.hub.api.LlmParamUtils;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.llm.LlmCatalogUtils;
import tungnn.tutor.java.tool.llm.LlmChoice;

final class TranslatorFactory {

    static final String DUMMY = "dummy";
    static final String CONFIG_FILE = "llm.properties";
    static final String MODEL_HINT = "Pick a provider and a model it runs; the effort and temperature are optional.\n"
            + "Defaults of these fields: DEV_DESK_DEFAULT_PROVIDER, _MODEL, _EFFORT, _TEMPERATURE.\n"
            + "dummy = no LLM call, for trying the tool. claude-chat needs no key.";

    static final String DOCUMENT_MODEL_HINT = MODEL_HINT
            + "\nclaude-skill = a Claude Code skill translates the whole file"
            + " (.md, .txt, .docx only), without translation memory.";
    static final String SKILL_PARAM = "skill";
    static final String ENV_DEFAULT_PREFIX = LlmParamUtils.ENV_DEFAULT_PREFIX;

    private static final String SKILL_ENV_PREFIX = "DOCTRANS_CLAUDE_SKILL";
    static final String DEFAULT_SKILL = "dich-sach-dong-y";
    private static final String ENV_MAX_CONCURRENCY = "DOCTRANS_MAX_CONCURRENCY";
    private static final String ENV_MAX_BATCH_UNITS = "DOCTRANS_MAX_BATCH_UNITS";
    private static final String ENV_MAX_BATCH_CHARS = "DOCTRANS_MAX_BATCH_CHARS";

    private static final String ENV_PROMPT_DIR = "DOCTRANS_PROMPT_DIR";
    private static final String ENV_PROMPT = "DOCTRANS_PROMPT";

    private final Path dataDir;
    private final Path configFile;

    TranslatorFactory(Path dataDir) {
        this.dataDir = Objects.requireNonNull(dataDir, "dataDir must not be null");
        this.configFile = dataDir.resolve(CONFIG_FILE);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static Integer parseInt(String s) {
        try {
            return s == null ? null : Integer.valueOf(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    LlmChoice defaultSettings() {
        try {
            return LlmChoice.fromEnv(lookup(), ENV_DEFAULT_PREFIX);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    String defaultProvider(boolean withSkill) {
        var settings = defaultSettings();
        var name = settings == null ? null : settings.provider();
        return name != null && providerOptions(withSkill).contains(name) ? name : DUMMY;
    }

    String defaultModelKey() {
        var settings = defaultSettings();
        return settings == null ? null : settings.model();
    }

    static Map<String, List<String>> providerModels(boolean withSkill) {
        var options = new LinkedHashMap<>(LlmCatalogUtils.modelKeysByProvider(true));
        if (withSkill) {
            options.put(LlmCatalogUtils.CLAUDE_SKILL, LlmCatalogUtils.claudeSkillModelKeys());
        }
        options.put(DUMMY, List.of());
        return options;
    }

    static List<String> providerOptions(boolean withSkill) {
        return List.copyOf(providerModels(withSkill).keySet());
    }

    static boolean isDummy(String provider) {
        return provider != null && DUMMY.equalsIgnoreCase(provider.strip());
    }

    LlmChoice settingsOf(Map<String, Object> in) throws ToolException {
        var values = LlmParamUtils.values(in, "");
        if (isDummy(values[0])) {
            return null;
        }
        try {
            var settings = LlmChoice.resolve(values[0], values[1], values[2], values[3], defaultSettings());
            if (settings == null) {
                throw new ToolException("Choose an LLM provider and model, or set "
                        + ENV_DEFAULT_PREFIX
                        + "_PROVIDER and "
                        + ENV_DEFAULT_PREFIX
                        + "_MODEL. Config file: "
                        + configFile.toAbsolutePath());
            }
            return settings;
        } catch (IllegalArgumentException e) {
            throw new ToolException("Invalid LLM: " + e.getMessage(), e);
        }
    }

    Optional<DocumentTranslator> documentTranslator(LlmChoice settings, String skill, DocumentFormat format)
            throws ToolException {
        if (settings == null || !settings.isClaudeSkill()) {
            return Optional.empty();
        }
        return Optional.of(
                switch (format) {
                    case MARKDOWN, DOCX -> skillTranslator(settings, skill);
                    case XLSX, PPTX ->
                        throw new ToolException(
                                LlmCatalogUtils.CLAUDE_SKILL + " supports only .md, .txt and .docx files");
                });
    }

    private DocumentTranslator skillTranslator(LlmChoice settings, String skill) throws ToolException {
        try {
            return LlmTranslatorUtils.skillTranslator(settings, lookup(), SKILL_ENV_PREFIX, DEFAULT_SKILL, skill);
        } catch (IllegalArgumentException e) {
            throw new ToolException("Invalid Claude skill settings: " + e.getMessage());
        }
    }

    TextTranslator create(LlmChoice settings) throws ToolException {
        if (settings == null) {
            return new DummyTextTranslator();
        }
        if (settings.isEngine()) {
            throw new ToolException(
                    settings.provider() + " translates whole documents only, pick another provider here");
        }
        UnaryOperator<String> lookup = lookup();
        try {
            var translator = LlmTranslatorUtils.textTranslator(settings, lookup);
            Integer concurrency = parseInt(lookup.apply(ENV_MAX_CONCURRENCY));
            var prompts = prompts(lookup);
            try {
                return translator.apply(concurrency, prompts);
            } catch (IllegalArgumentException e) {
                throw new ToolException("Invalid translator settings: " + e.getMessage());
            }
        } catch (IllegalArgumentException e) {
            throw new ToolException("Incomplete LLM configuration: "
                    + e.getMessage()
                    + ". Set the environment variable or add it to the file "
                    + configFile.toAbsolutePath());
        }
    }

    private LlmTextTranslator.Prompts prompts(UnaryOperator<String> lookup) throws ToolException {
        String dir = blankToNull(lookup.apply(ENV_PROMPT_DIR));
        try {
            return LlmTextTranslator.Prompts.load(dir == null ? null : dataDir.resolve(dir), lookup.apply(ENV_PROMPT));
        } catch (IllegalArgumentException | UncheckedIOException e) {
            throw new ToolException("Invalid prompt settings: " + e.getMessage());
        }
    }

    BatchOverride batchOverride() throws ToolException {
        UnaryOperator<String> lookup = lookup();
        var override = new BatchOverride(
                parseInt(lookup.apply(ENV_MAX_BATCH_UNITS)), parseInt(lookup.apply(ENV_MAX_BATCH_CHARS)));
        try {
            override.applyTo(new BatchPolicy(1, 1));
        } catch (IllegalArgumentException e) {
            throw new ToolException("Invalid batch settings: " + e.getMessage());
        }
        return override;
    }

    private UnaryOperator<String> lookup() {
        Properties file = loadConfigFile();
        return key -> {
            if (key == null) {
                return null;
            }
            String env = blankToNull(System.getenv(key));
            return env != null ? env : blankToNull(file.getProperty(key));
        };
    }

    private Properties loadConfigFile() {
        Properties p = new Properties();
        if (Files.isRegularFile(configFile)) {
            try (Reader r = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
                p.load(r);
            } catch (IOException ignored) {
            }
        }
        return p;
    }
}
