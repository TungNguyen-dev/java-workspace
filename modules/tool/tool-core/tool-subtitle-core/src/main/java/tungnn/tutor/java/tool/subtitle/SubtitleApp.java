package tungnn.tutor.java.tool.subtitle;

import java.io.PrintStream;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.config.LlmOptions;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.foundation.cli.ArgsSpec;
import tungnn.tutor.java.foundation.cli.ArgsUtils;
import tungnn.tutor.java.foundation.cli.ParsedArgs;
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

    private static final String LLM_MODEL_OPTION = "llm-model";

    private static final ArgsSpec SPEC = ArgsSpec.builder()
            .value("lang", "out", "model", "to", "provider", LLM_MODEL_OPTION, "effort", "temperature")
            .flag("no-mux", "translate")
            .requires("translate", "to", "provider", LLM_MODEL_OPTION, "effort", "temperature")
            .build();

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
            var config = SubtitleConfig.fromEnv(env, arguments.options().value("model"));
            var outputDir = arguments.options().value("out");
            var request = new SubtitleRequest(
                    Path.of(arguments.video()),
                    outputDir == null ? null : Path.of(outputDir),
                    new TranscribeOptions(arguments.options().value("lang")),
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

    private record Arguments(String video, ParsedArgs options, boolean mux, String translateTo, LlmOptions llm) {

        static Arguments parse(String[] args) {
            var parsed = ArgsUtils.parse(args, SPEC);
            var positionals = parsed.positionals();
            if (positionals.isEmpty()) {
                throw new IllegalArgumentException("Missing video file");
            }
            if (positionals.size() > 1) {
                throw new IllegalArgumentException("Expected exactly one video");
            }
            var target = parsed.value("to");
            if (parsed.flag("translate") && target == null) {
                target = SubtitleRequest.DEFAULT_TRANSLATE_TO;
            }
            var llm = LlmOptions.from(parsed, field -> field.equals(LlmOptions.MODEL) ? LLM_MODEL_OPTION : field);
            return new Arguments(positionals.getFirst(), parsed, !parsed.flag("no-mux"), target, llm);
        }
    }
}
