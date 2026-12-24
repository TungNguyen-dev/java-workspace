package tungnn.tutor.java.tool.subtitle;

import java.io.PrintStream;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import tungnn.tutor.java.tool.subtitle.config.SubtitleConfig;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.TranscribeOptions;
import tungnn.tutor.java.tool.subtitle.core.engine.WhisperCppEngine;
import tungnn.tutor.java.tool.subtitle.core.media.AudioExtractor;
import tungnn.tutor.java.tool.subtitle.core.media.SubtitleMuxer;
import tungnn.tutor.java.tool.subtitle.core.process.CommandRunner;
import tungnn.tutor.java.tool.subtitle.core.process.ProcessCommandRunner;
import tungnn.tutor.java.tool.subtitle.service.SubtitleRequest;
import tungnn.tutor.java.tool.subtitle.service.SubtitleService;

public final class SubtitleApp {

    private static final String USAGE = """
        Usage: <video> [--lang code|auto] [--out dir] [--model path] [--no-mux]\
        """;

    private static final Set<String> VALUE_OPTIONS = Set.of("--lang", "--out", "--model");

    private SubtitleApp() {}

    public static void main(String[] args) {
        var code = run(args, System.getenv(), System.out, System.err);
        if (code != 0) {
            System.exit(code);
        }
    }

    static int run(String[] args, Map<String, String> env, PrintStream out, PrintStream err) {
        return run(args, env, new ProcessCommandRunner(), out, err);
    }

    static int run(String[] args, Map<String, String> env, CommandRunner runner, PrintStream out, PrintStream err) {
        try {
            var arguments = Arguments.parse(args);
            var config = SubtitleConfig.fromEnv(env, arguments.options().get("--model"));
            var outputDir = arguments.options().get("--out");
            var request = new SubtitleRequest(
                    Path.of(arguments.video()),
                    outputDir == null ? null : Path.of(outputDir),
                    new TranscribeOptions(arguments.options().get("--lang")),
                    arguments.mux());
            var service = new SubtitleService(
                    new WhisperCppEngine(config.whisper(), runner),
                    new AudioExtractor(config.ffmpegPath(), config.ffprobePath(), config.timeout(), runner),
                    new SubtitleMuxer(config.ffmpegPath(), config.ffprobePath(), config.timeout(), runner));

            var result = service.generate(request);
            out.println(result.srt());
            out.println(result.vtt());
            if (result.muxedVideo() != null) {
                out.println(result.muxedVideo());
            } else if (request.mux()) {
                err.println("No speech detected: the video was not muxed");
            }
            return 0;
        } catch (SubtitleException e) {
            err.println(e.getMessage());
            return 1;
        } catch (IllegalArgumentException e) {
            err.println(e.getMessage());
            err.println(USAGE);
            return 2;
        }
    }

    private record Arguments(String video, Map<String, String> options, boolean mux) {

        static Arguments parse(String[] args) {
            String video = null;
            var options = new HashMap<String, String>();
            var mux = true;
            for (var i = 0; i < args.length; i++) {
                var argument = args[i];
                if (argument.equals("--no-mux")) {
                    mux = false;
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
            return new Arguments(video, options, mux);
        }
    }
}
