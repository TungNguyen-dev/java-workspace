package tungnn.tutor.java.tool.hub.plugin.doctrans;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.ai.util.LlmClientUtils;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentFormat;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.document.impl.ClaudeSkillDocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.text.BatchOverride;
import tungnn.tutor.java.tool.doctrans.core.translator.text.BatchPolicy;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.text.impl.DummyTextTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.text.impl.LlmTextTranslator;
import tungnn.tutor.java.tool.hub.api.ToolException;

final class TranslatorFactory {

    static final String DUMMY = "dummy";
    static final List<String> PROVIDERS = List.of(
            DUMMY,
            "google-genai",
            "openai",
            "anthropic",
            "deepseek",
            "mistral-ai",
            "groq",
            "openrouter",
            "hugging-face",
            "ollama-openai",
            "ollama",
            "lm-studio",
            "claude");
    static final String CLAUDE_SKILL = "claude-skill";
    static final String CONFIG_FILE = "llm.properties";
    static final String MODEL_HINT = "Format: provider[:model][:effort]. Empty model = provider default."
            + " The effort (low, medium, high, xhigh, max) is only for claude.\n"
            + "Examples: deepseek | deepseek:deepseek-flash | anthropic:claude-sonnet-5-5 | claude:opus-5.5:high"
            + " | google-genai:gemini-3.8-flash | openai:gpt-4o-mini\n"
            + "Default: DOCTRANS_TRANSLATOR_PROVIDER, else the first provider whose API key is set"
            + " (e.g. DEEPSEEK_API_KEY).\n"
            + "dummy = no LLM call, for trying the tool. claude needs no key.";

    static final String DOCUMENT_MODEL_HINT = MODEL_HINT
            + "\nclaude-skill[:model][:effort] = a Claude Code skill translates the whole file"
            + " (.md, .txt, .docx only), without translation memory.";

    private static final String SKILL_ENV_PREFIX = "DOCTRANS_CLAUDE_SKILL";
    private static final String ENV_MARKDOWN_SKILL = "DOCTRANS_CLAUDE_SKILL_MARKDOWN";
    private static final String ENV_DOCX_SKILL = "DOCTRANS_CLAUDE_SKILL_DOCX";
    private static final String DEFAULT_MARKDOWN_SKILL = "dich-giao-trinh-markdown";
    private static final String DEFAULT_DOCX_SKILL = "dich-giao-trinh-docx";

    private static final String ENV_DEFAULT_PROVIDER = "DOCTRANS_TRANSLATOR_PROVIDER";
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

    String defaultModel() {
        UnaryOperator<String> lookup = lookup();
        String configured = blankToNull(lookup.apply(ENV_DEFAULT_PROVIDER));
        if (configured != null && isSpec(configured)) {
            return configured;
        }
        for (String p : PROVIDERS) {
            if (DUMMY.equals(p)) {
                continue;
            }
            var keyEnv = LlmProvider.from(p).apiKeyEnv();
            if (keyEnv.isPresent() && blankToNull(lookup.apply(keyEnv.get())) != null) {
                return p;
            }
        }
        return DUMMY;
    }

    private static boolean isSpec(String spec) {
        if (DUMMY.equalsIgnoreCase(spec) || isSkill(spec)) {
            return true;
        }
        try {
            return LlmSpec.parse(spec) != null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    static boolean isSkill(String spec) {
        return spec != null
                && (spec.strip().equalsIgnoreCase(CLAUDE_SKILL)
                        || spec.strip().toLowerCase(Locale.ROOT).startsWith(CLAUDE_SKILL + ":"));
    }

    Optional<DocumentTranslator> documentTranslator(String spec, DocumentFormat format) throws ToolException {
        if (!isSkill(spec)) {
            return Optional.empty();
        }
        LlmSpec skill;
        try {
            skill = LlmSpec.parse("claude" + spec.strip().substring(CLAUDE_SKILL.length()));
        } catch (IllegalArgumentException e) {
            throw new ToolException("Invalid Claude skill model: " + e.getMessage(), e);
        }
        return Optional.of(
                switch (format) {
                    case MARKDOWN -> skillTranslator(skill, ENV_MARKDOWN_SKILL, DEFAULT_MARKDOWN_SKILL);
                    case DOCX -> skillTranslator(skill, ENV_DOCX_SKILL, DEFAULT_DOCX_SKILL);
                    case XLSX, PPTX ->
                        throw new ToolException(CLAUDE_SKILL + " supports only .md, .txt and .docx files");
                });
    }

    private DocumentTranslator skillTranslator(LlmSpec skill, String skillEnv, String defaultSkill)
            throws ToolException {
        UnaryOperator<String> lookup = lookup();
        try {
            var options =
                    ClaudeSkillDocumentTranslator.options(lookup, SKILL_ENV_PREFIX, skill.model(), skill.effort());
            return ClaudeSkillDocumentTranslator.create(lookup, SKILL_ENV_PREFIX, skillEnv, defaultSkill, options);
        } catch (IllegalArgumentException e) {
            throw new ToolException("Invalid Claude skill settings: " + e.getMessage());
        }
    }

    TextTranslator create(String spec) throws ToolException {
        if (spec == null || DUMMY.equalsIgnoreCase(spec.strip())) {
            return new DummyTextTranslator();
        }
        if (isSkill(spec)) {
            throw new ToolException(CLAUDE_SKILL + " translates whole documents only, pick another model here");
        }
        UnaryOperator<String> lookup = lookup();
        try {
            var client = LlmClientUtils.create(LlmSpec.parse(spec), lookup);
            Integer concurrency = parseInt(lookup.apply(ENV_MAX_CONCURRENCY));
            var prompts = prompts(lookup);
            try {
                return LlmTextTranslator.create(client, concurrency, prompts);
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
