package tungnn.tutor.java.tool.doctrans.tcm;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import tungnn.tutor.java.ai.chat.cache.CacheMode;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.tcm.core.ChatSpecUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepModels;
import tungnn.tutor.java.tool.doctrans.tcm.core.glossary.FileGlossarySource;
import tungnn.tutor.java.tool.doctrans.tcm.core.glossary.GlossarySource;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.GatePolicy;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.QualityGateException;
import tungnn.tutor.java.tool.doctrans.tcm.service.ClaudeEngineSettings;
import tungnn.tutor.java.tool.doctrans.tcm.service.StepChats;
import tungnn.tutor.java.tool.doctrans.tcm.service.TcmRunException;
import tungnn.tutor.java.tool.doctrans.tcm.service.TcmTranslationRequest;
import tungnn.tutor.java.tool.doctrans.tcm.service.TcmTranslationService;

public class TcmDocTransApp {

    private static final String USAGE =
            "Usage: TcmDocTransApp <input.docx|md|txt>... [--lang VI] [--out dir] [--steps %s] [--no-refine] [--glossary file.csv|tsv|md]"
                            .formatted(StepId.validNames().replace(", ", ","))
                    + " [--cache on|off|refresh] [--llm"
                    + " <correct-text|translate|refine-translation|format-formulas|default>=<model-key[@effort]>]..."
                    + " (translate and default also take claude-skill-<model>[/<skill>] and claude-session-<model>, e.g. claude-skill-opus-5.5/dich-sach-dong-y@high)";

    static void main(String[] args) throws IOException {
        Args parsed;
        StepModels models;
        try {
            parsed = parse(args);
            models = ChatSpecUtils.models(parsed.llm(), System::getenv);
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
        var llm = new LinkedHashMap<String, String>();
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
                case "--cache" -> cache = CacheMode.parse(value(args, ++i, "--cache"));
                case "--llm" -> addLlm(llm, value(args, ++i, "--llm"));
                default -> throw new IllegalArgumentException("Unknown option: " + args[i]);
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
        var request = new TcmTranslationRequest(source, lang, out, steps, glossary, cache, null, null);
        return new Args(sources, request, llm);
    }

    private static void addLlm(Map<String, String> llm, String assignment) {
        var separator = assignment.indexOf('=');
        if (separator < 1) {
            throw new IllegalArgumentException("Option --llm needs <step>=<spec>, got '" + assignment + "'");
        }
        var key = assignment.substring(0, separator).strip().toLowerCase(Locale.ROOT);
        var spec = assignment.substring(separator + 1).strip();
        ChatSpecUtils.checkOverride(key, spec);
        llm.put(key, spec);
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

    record Args(List<Path> sources, TcmTranslationRequest request, Map<String, String> llm) {}
}
