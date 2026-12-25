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
        var sources = Arrays.stream(args)
                .takeWhile(arg -> !arg.startsWith("-"))
                .map(Path::of)
                .toList();
        if (sources.isEmpty()) {
            throw new IllegalArgumentException("Missing input file");
        }
        var source = sources.getFirst();
        var lang = LanguageCode.VI;
        var out = source.toAbsolutePath().getParent();
        Set<StepId> steps = StepId.all();
        var refine = true;
        GlossarySource glossary = null;
        Path glossaryDir = null;
        var llm = StepLlmOptions.NONE;
        String skill = null;
        var claudeSession = false;
        var cache = CacheMode.ON;
        for (int i = sources.size(); i < args.length; i++) {
            if (args[i].startsWith("--cache=")) {
                cache = CacheMode.parse(args[i].substring("--cache=".length()));
                continue;
            }
            switch (args[i]) {
                case "--lang" -> lang = parseLanguage(value(args, ++i, "--lang"));
                case "--out" -> out = Path.of(value(args, ++i, "--out"));
                case "--steps" -> steps = StepId.parse(value(args, ++i, "--steps"));
                case "--no-refine" -> refine = false;
                case "--glossary" -> glossary = new FileGlossarySource(Path.of(value(args, ++i, "--glossary")));
                case "--glossary-dir" -> glossaryDir = Path.of(value(args, ++i, "--glossary-dir"));
                case "--cache" -> cache = CacheMode.parse(value(args, ++i, "--cache"));
                case "--skill" -> skill = value(args, ++i, "--skill");
                case "--claude-session" -> claudeSession = true;
                default -> {
                    llm = addLlm(llm, args[i], i + 1 < args.length ? args[i + 1] : null);
                    i++;
                }
            }
        }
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

    private static StepLlmOptions addLlm(StepLlmOptions llm, String option, String value) {
        if (!option.startsWith("--")) {
            throw new IllegalArgumentException("Unknown option: " + option);
        }
        var name = option.substring(2);
        var key = ChatSpecUtils.DEFAULT_KEY;
        var field = name;
        var dash = name.lastIndexOf('-');
        if (dash > 0) {
            key = name.substring(0, dash);
            field = name.substring(dash + 1);
        }
        if (!LlmOptions.isField(field)) {
            throw new IllegalArgumentException("Unknown option: " + option);
        }
        if (value == null) {
            throw new IllegalArgumentException("Option " + option + " needs a value");
        }
        return llm.with(key, field, value.strip());
    }

    private static String value(String[] args, int index, String option) {
        if (index >= args.length) {
            throw new IllegalArgumentException("Option " + option + " needs a value");
        }
        return args[index];
    }

    private static LanguageCode parseLanguage(String code) {
        try {
            return LanguageCode.valueOf(code.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Unsupported language '" + code + "'. Valid codes: " + Arrays.toString(LanguageCode.values()));
        }
    }

    record Args(
            List<Path> sources,
            TcmTranslationRequest request,
            StepLlmOptions llm,
            String skill,
            boolean claudeSession) {}
}
