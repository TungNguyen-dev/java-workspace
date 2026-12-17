package tungnn.tutor.java.tool.hub.plugin.doctrans;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionException;
import org.pf4j.Extension;
import tungnn.tutor.java.ai.config.LlmModel;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationOptions;
import tungnn.tutor.java.tool.doctrans.core.cache.NoOpTranslationCache;
import tungnn.tutor.java.tool.doctrans.core.translator.text.BatchOverride;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslator;
import tungnn.tutor.java.tool.doctrans.service.TranslationService;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;

@Extension
public class TextTranslateTool implements ToolExtension {
    private volatile TranslatorFactory factory;

    @Override
    public void init(ToolContext ctx) {
        factory = new TranslatorFactory(TransSupport.dataDir(ctx));
    }

    @Override
    public ToolDescriptor descriptor() {
        return new ToolDescriptor(
                "text-trans",
                "Text Translator",
                "Quickly translate a piece of text with an LLM",
                "translation",
                ToolLayout.TRANSFORM);
    }

    @Override
    public List<ParamSpec> params() {
        TranslatorFactory f = factory != null ? factory : new TranslatorFactory(TransSupport.dataDir(null));
        return List.of(
                new ParamSpec("targetLang", TransSupport.LANGUAGE_TYPE, true, "Translate to", LanguageCode.VI.name()),
                new ParamSpec(
                        "model",
                        LlmModel.typeOf(TranslatorFactory.modelOptions(false)),
                        true,
                        "LLM model",
                        TranslatorFactory.modelOptions(false).contains(f.defaultModel())
                                ? f.defaultModel()
                                : TranslatorFactory.DUMMY,
                        TranslatorFactory.MODEL_HINT),
                new ParamSpec(
                        "useMemory",
                        "boolean",
                        false,
                        "Translation memory",
                        "true",
                        "Reuse earlier translations from the local memory, skipping the LLM call on an exact match."),
                new ParamSpec("text", "text", true, "Source text"),
                TransSupport.instructionsParam());
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, Object> in) throws ToolException {
        String text = in.get("text").toString();
        LanguageCode target = TransSupport.language(in.get("targetLang"));
        String model = in.get("model") == null || in.get("model").toString().isBlank()
                ? null
                : in.get("model").toString().strip();
        boolean dummy = TranslatorFactory.DUMMY.equalsIgnoreCase(model);
        var options = dummy ? TranslationOptions.NONE : TransSupport.options(in.get("instructions"));
        boolean useMemory = Boolean.TRUE.equals(in.get("useMemory")) && !dummy;
        TranslatorFactory f = factory != null ? factory : new TranslatorFactory(TransSupport.dataDir(ctx));
        return TransSupport.withPluginClassLoader(() -> {
            var memory = useMemory ? TransSupport.memory(ctx) : NoOpTranslationCache.INSTANCE;
            // Created on first use, so a memory hit works even when the provider is not configured.
            TextTranslator translator = request -> {
                try {
                    return f.create(model).translate(request);
                } catch (ToolException e) {
                    throw new CompletionException(e);
                }
            };
            var service = TranslationService.create(translator, memory, BatchOverride.NONE);
            TextTranslationResult.Single result;
            try {
                result = service.translateText(text, target, options);
            } catch (CompletionException e) {
                throw e.getCause() instanceof ToolException cause ? cause : e;
            }
            return switch (result) {
                case TextTranslationResult.Failure fail ->
                    throw new ToolException(
                            "Translation failed: " + fail.error().message());
                case TextTranslationResult.Success ok -> {
                    var translated = ok.translatedText();
                    if (!options.instructions().isEmpty()) {
                        yield new ToolResult(true, translated.translatedContent(), TransSupport.INSTRUCTIONS_NOTE);
                    }
                    yield translated.fromMemory()
                            ? new ToolResult(
                                    true, translated.translatedContent(), "Taken from translation memory (no LLM call)")
                            : ToolResult.ok(translated.translatedContent());
                }
            };
        });
    }
}
