package tungnn.tutor.java.tool.subtitle;

import java.io.PrintStream;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.config.LlmOptions;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.tool.llm.LlmChoice;
import tungnn.tutor.java.tool.subtitle.config.SubtitleConfig;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.TranscribeOptions;
import tungnn.tutor.java.tool.subtitle.core.process.CommandRunner;
import tungnn.tutor.java.tool.subtitle.core.process.ProcessCommandRunner;
import tungnn.tutor.java.tool.subtitle.core.translate.CueTranslator;
import tungnn.tutor.java.tool.subtitle.core.translate.LlmCueTranslator;
import tungnn.tutor.java.tool.subtitle.service.SubtitleRequest;
import tungnn.tutor.java.tool.subtitle.service.SubtitleService;

public final class SubtitleApp {

    private static final String USAGE = """
        Usage: <video> [--lang code|auto] [--out dir] [--model path] [--no-mux]
               [--translate [--to code] [--provider p] [--llm-model m] [--effort e] [--temperature t]]\
        """;

    private static final Set<String> LLM_OPTIONS = Set.of("--provider", "--llm-model", "--effort", "--temperature");
    private static final Set<String> VALUE_OPTIONS = Set.of("--lang", "--out", "--model", "--to");

    private SubtitleApp() {}

    public static void main(String[] args) {
        var code = run(args, System.getenv(), System.out, System.err);
        if (code != 0) {
            System.exit(code);
        }
    }

    static int run(String[] args, Map<String, String> env, PrintStream out, PrintStream err) {
        return run(args, env, new ProcessCommandRunner(), LlmCueTranslator::create, out, err);
    }

    static int run(
            String[] args,
            Map<String, String> env,
            CommandRunner runner,
            BiFunction<LlmChoice, UnaryOperator<String>, CueTranslator> translators,
            PrintStream out,
            PrintStream err) {
        try {
            var arguments = Arguments.parse(args);
            var config = SubtitleConfig.fromEnv(env, arguments.options().get("--model"));
            var outputDir = arguments.options().get("--out");
            var request = new SubtitleRequest(
                    Path.of(arguments.video()),
                    outputDir == null ? null : Path.of(outputDir),
                    new TranscribeOptions(arguments.options().get("--lang")),
                    arguments.mux(),
                    arguments.translateTo());
            // built before transcribing, so that a missing LLM setting fails at once
            var translator =
                    request.translateTo() == null ? null : translators.apply(llmChoice(arguments.llm(), env), env::get);
            var result = SubtitleService.create(config, runner, translator).generate(request);
            out.println(result.srt());
            out.println(result.vtt());
            if (result.translation() != null) {
                out.println(result.translatedSrt());
                out.println(result.translatedVtt());
            } else if (request.translateTo() != null) {
                err.println("Translation skipped: no speech detected or it is already in the target language");
            }
            if (result.muxedVideo() != null) {
                out.println(result.muxedVideo());
            } else if (request.mux()) {
                err.println("No speech detected: the video was not muxed");
            }
            return 0;
        } catch (SubtitleException e) {
            err.println(e.getMessage());
            return 1;
        } catch (IllegalArgumentException | IllegalStateException e) {
            err.println(e.getMessage());
            err.println(USAGE);
            return 2;
        }
    }

    private static LlmChoice llmChoice(LlmOptions options, Map<String, String> env) {
        var settings = options.settings(LlmSettings.fromEnv(env::get, SubtitleConfig.ENV_LLM_PREFIX));
        if (settings == null) {
            throw new IllegalArgumentException("Translation needs a model: use --provider and --llm-model or set "
                    + SubtitleConfig.ENV_LLM_PREFIX
                    + "_PROVIDER and "
                    + SubtitleConfig.ENV_LLM_PREFIX
                    + "_MODEL");
        }
        return LlmChoice.of(settings);
    }

    private record Arguments(
            String video, Map<String, String> options, boolean mux, String translateTo, LlmOptions llm) {

        static Arguments parse(String[] args) {
            String video = null;
            var options = new HashMap<String, String>();
            var mux = true;
            var translate = false;
            var llm = LlmOptions.NONE;
            for (var i = 0; i < args.length; i++) {
                var argument = args[i];
                if (argument.equals("--no-mux")) {
                    mux = false;
                } else if (argument.equals("--translate")) {
                    translate = true;
                } else if (LLM_OPTIONS.contains(argument)) {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("Missing value for " + argument);
                    }
                    var field = argument.equals("--llm-model") ? LlmOptions.MODEL : argument.substring(2);
                    llm = llm.with(field, args[++i]);
                } else if (VALUE_OPTIONS.contains(argument)) {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("Missing value for " + argument);
                    }
                    options.put(argument, args[++i]);
                } else if (argument.startsWith("--")) {
                    throw new IllegalArgumentException("Unknown option: " + argument);
                } else if (video == null) {
                    video = argument;
                } else {
                    throw new IllegalArgumentException("Expected exactly one video");
                }
            }
            if (video == null) {
                throw new IllegalArgumentException("Missing video file");
            }
            var target = options.get("--to");
            if (!translate && (target != null || !llm.equals(LlmOptions.NONE))) {
                throw new IllegalArgumentException("Translation options need --translate");
            }
            if (translate && target == null) {
                target = SubtitleRequest.DEFAULT_TRANSLATE_TO;
            }
            return new Arguments(video, options, mux, target, llm);
        }
    }
}
