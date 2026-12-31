package tungnn.tutor.java.tool.doctrans.tcm;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.advisor.cache.CacheMode;
import tungnn.tutor.java.ai.config.LlmOptions;
import tungnn.tutor.java.foundation.cli.ArgsSpec;
import tungnn.tutor.java.foundation.cli.ArgsUtils;
import tungnn.tutor.java.foundation.cli.ParsedArgs;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.tcm.core.ChatSpecUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepLlmOptions;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepModels;
import tungnn.tutor.java.tool.doctrans.tcm.core.glossary.FileGlossarySource;
import tungnn.tutor.java.tool.doctrans.tcm.core.glossary.GlossarySource;
import tungnn.tutor.java.tool.doctrans.tcm.core.glossary.GlossarySourceUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.GatePolicy;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.QualityGateException;
import tungnn.tutor.java.tool.doctrans.tcm.service.ClaudeEngineSettings;
import tungnn.tutor.java.tool.doctrans.tcm.service.StepChats;
import tungnn.tutor.java.tool.doctrans.tcm.service.TcmRunException;
import tungnn.tutor.java.tool.doctrans.tcm.service.TcmTranslationRequest;
import tungnn.tutor.java.tool.doctrans.tcm.service.TcmTranslationService;

public class TcmDocTransApp {

    private static final String USAGE =
            "Usage: TcmDocTransApp <input.docx|md|txt>... [--lang VI] [--out dir] [--steps %s] [--no-refine] [--glossary file.csv|tsv|md] [--glossary-dir dir]"
                            .formatted(StepId.validNames().replace(", ", ","))
                    + " [--cache on|off|refresh] [--provider p] [--model m] [--effort e] [--temperature t]"
                    + " [--<correct-text|translate|refine-translation|format-formulas>-<provider|model|effort|temperature>"
                    + " v]... [--skill name | --claude-session] (both need the claude-cli provider for translate, e.g."
                    + " --provider claude-cli --model claude-opus-5.6 --effort high --skill dich-sach-dong-y)";

    private static final List<String> VALUE_OPTIONS =
            List.of("lang", "out", "steps", "glossary", "glossary-dir", "cache", "skill");
    private static final List<String> FLAGS = List.of("no-refine", "claude-session");

    private static final ArgsSpec SPEC = ArgsSpec.builder()
            .positionalsFirst()
            .value(VALUE_OPTIONS)
            .flag(FLAGS.toArray(String[]::new))
            .dynamicValues(name -> LlmOptions.isField(llmOption(name).field()))
            .build();

    static void main(String[] args) throws IOException {
        Args parsed;
        StepModels models;
        try {
            parsed = parse(args, System::getenv);
            models = ChatSpecUtils.models(parsed.llm(), System::getenv, parsed.skill(), parsed.claudeSession());
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.err.println(USAGE);
            System.exit(1);
            return;
        }

        var service = new TcmTranslationService(
                StepChats.of(models.specs(), System::getenv),
                GatePolicy.defaults(),
                ClaudeEngineSettings.fromEnv(System::getenv, models.translateSpec(), models.translateSkill()));
        var request = parsed.request().withTranslationEngine(models.engine());
        try {
            if (parsed.sources().size() > 1) {
                var batch = service.runAll(parsed.sources(), request);
                System.out.println(batch.render());
                if (!batch.failures().isEmpty()) {
                    System.exit(1);
                }
                return;
            }
            var report = service.run(request);
            System.out.println(report.render());
        } catch (QualityGateException e) {
            if (e.report() != null) {
                System.out.println(e.report());
            }
            System.err.println(e.getMessage());
            System.exit(1);
        } catch (TcmRunException e) {
            if (e.report() != null) {
                System.out.println(e.report());
            }
            System.err.println(e.getMessage());
            System.exit(1);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }

    static Args parse(String[] args) {
        return parse(args, key -> null);
    }

    static Args parse(String[] args, UnaryOperator<String> env) {
        var parsed = ArgsUtils.parse(args, SPEC);
        var sources = parsed.positionals().stream().map(Path::of).toList();
        if (sources.isEmpty()) {
            throw new IllegalArgumentException("Missing input file");
        }
        var source = sources.getFirst();
        var lang = parsed.has("lang") ? parseLanguage(parsed.value("lang")) : LanguageCode.VI;
        var out = parsed.has("out")
                ? Path.of(parsed.value("out"))
                : source.toAbsolutePath().getParent();
        Set<StepId> steps = parsed.has("steps") ? StepId.parse(parsed.value("steps")) : StepId.all();
        var refine = !parsed.flag("no-refine");
        GlossarySource glossary =
                parsed.has("glossary") ? new FileGlossarySource(Path.of(parsed.value("glossary"))) : null;
        var glossaryDir = parsed.has("glossary-dir") ? Path.of(parsed.value("glossary-dir")) : null;
        var llm = llmOptions(parsed);
        var skill = parsed.value("skill");
        var claudeSession = parsed.flag("claude-session");
        var cache = parsed.has("cache") ? CacheMode.parse(parsed.value("cache")) : CacheMode.ON;
        if (!refine) {
            steps.remove(StepId.REBUILD_STRUCTURE);
            steps.remove(StepId.REFINE_TRANSLATION);
            steps.remove(StepId.FORMAT_FORMULAS);
            if (steps.isEmpty()) {
                throw new IllegalArgumentException("--no-refine leaves no step to run");
            }
        }
        if (glossaryDir == null) {
            glossaryDir = GlossarySourceUtils.glossaryDir(env);
        }
        var userGlossary = GlossarySourceUtils.userSource(glossaryDir, glossary);
        var request = new TcmTranslationRequest(source, lang, out, steps, userGlossary, cache, null, null);
        return new Args(sources, request, llm, skill, claudeSession);
    }

    private static StepLlmOptions llmOptions(ParsedArgs parsed) {
        var llm = StepLlmOptions.NONE;
        for (var option : parsed.options()) {
            if (VALUE_OPTIONS.contains(option.name()) || FLAGS.contains(option.name())) {
                continue;
            }
            var name = llmOption(option.name());
            llm = llm.with(name.key(), name.field(), option.value().strip());
        }
        return llm;
    }

    private static LlmOption llmOption(String name) {
        var dash = name.lastIndexOf('-');
        return dash > 0
                ? new LlmOption(name.substring(0, dash), name.substring(dash + 1))
                : new LlmOption(ChatSpecUtils.DEFAULT_KEY, name);
    }

    private static LanguageCode parseLanguage(String code) {
        try {
            return LanguageCode.valueOf(code.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Unsupported language '" + code + "'. Valid codes: " + Arrays.toString(LanguageCode.values()));
        }
    }

    private record LlmOption(String key, String field) {}

    record Args(
            List<Path> sources,
            TcmTranslationRequest request,
            StepLlmOptions llm,
            String skill,
            boolean claudeSession) {}
}
