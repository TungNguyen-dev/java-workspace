package tungnn.tutor.java.tool.hub.plugin.subtitle;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.pf4j.Extension;
import tungnn.tutor.java.tool.hub.api.LlmParamUtils;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.PluginClassLoaderUtils;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.llm.LlmCatalogUtils;
import tungnn.tutor.java.tool.llm.LlmChoice;
import tungnn.tutor.java.tool.llm.LlmEnv;
import tungnn.tutor.java.tool.subtitle.config.SubtitleConfig;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.TranscribeOptions;
import tungnn.tutor.java.tool.subtitle.core.process.CommandRunner;
import tungnn.tutor.java.tool.subtitle.core.process.ProcessCommandRunner;
import tungnn.tutor.java.tool.subtitle.core.translate.CueTranslator;
import tungnn.tutor.java.tool.subtitle.core.translate.LlmCueTranslator;
import tungnn.tutor.java.tool.subtitle.core.translate.TranslationFailedException;
import tungnn.tutor.java.tool.subtitle.service.SubtitleRequest;
import tungnn.tutor.java.tool.subtitle.service.SubtitleResult;
import tungnn.tutor.java.tool.subtitle.service.SubtitleService;

@Extension
public class SubtitleTool implements ToolExtension {

    // the download store of the app holds 200 MB, and a ToolFile is kept in memory and in the run history
    private static final long MAX_DOWNLOAD_BYTES = 200L * 1024 * 1024;
    private static final DateTimeFormatter RUN_NAME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-");

    private final Map<String, String> env;
    private final CommandRunner runner;
    private final long maxDownloadBytes;
    private final BiFunction<LlmChoice, UnaryOperator<String>, CueTranslator> translators;
    private volatile LlmEnv llmEnv;

    public SubtitleTool() {
        this(System.getenv(), new ProcessCommandRunner(), MAX_DOWNLOAD_BYTES, LlmCueTranslator::create);
    }

    SubtitleTool(
            Map<String, String> env,
            CommandRunner runner,
            long maxDownloadBytes,
            BiFunction<LlmChoice, UnaryOperator<String>, CueTranslator> translators) {
        this.translators = translators;
        this.env = env;
        this.runner = runner;
        this.maxDownloadBytes = maxDownloadBytes;
    }

    @Override
    public void init(ToolContext ctx) {
        if (ctx != null && ctx.dataDir() != null) {
            var dir = ctx.dataDir().toAbsolutePath();
            // The parent is the hub data root, so one llm.properties there serves every plugin
            llmEnv = LlmEnv.of(dir, dir.getParent());
        }
    }

    @Override
    public ToolDescriptor descriptor() {
        return new ToolDescriptor(
                "subtitle",
                "Video Subtitles",
                "Create subtitles of a video with whisper.cpp, optionally translate them, and add them as soft tracks",
                "media",
                ToolLayout.FILE);
    }

    @Override
    public List<ParamSpec> params() {
        var params = new ArrayList<>(List.of(
                new ParamSpec(
                        "file", "file", false, "Video file", null, "Up to 20 MB; use the path below for larger videos"),
                new ParamSpec(
                        "path",
                        "string",
                        false,
                        "Or path of a video",
                        null,
                        "Absolute path on the machine running Dev Desk"),
                new ParamSpec(
                        "language",
                        "string",
                        false,
                        "Spoken language",
                        TranscribeOptions.AUTO,
                        "ISO 639-1 code such as en or vi; auto detects it"),
                new ParamSpec(
                        "mux",
                        "boolean",
                        false,
                        "Add the subtitle track to the video",
                        "true",
                        "mp4, m4v, mov, mkv or webm"),
                new ParamSpec(
                        "translate",
                        "boolean",
                        false,
                        "Translate the subtitles",
                        "false",
                        "Sends the subtitle text to the chosen LLM")));
        var translating = "translate=true";
        params.add(new ParamSpec(
                        "translateTo",
                        "string",
                        false,
                        "Translate to",
                        SubtitleRequest.DEFAULT_TRANSLATE_TO,
                        "Two-letter ISO 639-1 code")
                .withVisibleWhen(translating));
        var defaults = llmEnv().defaultChoiceOrNull(LlmParamUtils.ENV_DEFAULT_PREFIX);
        LlmParamUtils.specs(
                        "",
                        "LLM",
                        false,
                        LlmCatalogUtils.modelKeysByProvider(),
                        LlmCatalogUtils.effortKeysByModel(),
                        defaults == null ? null : defaults.provider(),
                        defaults == null ? null : defaults.model(),
                        null)
                .forEach(spec -> params.add(spec.withVisibleWhen(translating)));
        return params;
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, Object> in) throws ToolException {
        var upload = in.get("file") instanceof ToolFile file ? file : null;
        var path = in.get("path") == null ? "" : in.get("path").toString().strip();
        if ((upload == null) == path.isEmpty()) {
            throw new ToolException("Provide exactly one of: an uploaded video or the path of a video");
        }
        var options = options(in.get("language"));
        var mux = !"false".equalsIgnoreCase(String.valueOf(in.get("mux")));
        var video = upload == null ? existingVideo(path) : null;
        var translateTo = translateTo(in);

        return PluginClassLoaderUtils.withPluginClassLoader(SubtitleTool.class, () -> {
            var config = config();
            // built before transcribing, so that a wrong LLM setting fails at once
            var translator = translateTo == null ? null : translator(in);
            Path runDir = createRunDir(ctx);
            var succeeded = false;
            try {
                var input = upload == null ? video : save(upload, runDir.resolve("input"));
                var request = request(input, runDir.resolve("output"), options, mux, translateTo);
                ToolResult response;
                try {
                    var result =
                            SubtitleService.create(config, runner, translator).generate(request);
                    response = response(input, result, request);
                } catch (TranslationFailedException e) {
                    // the transcription is slow, so its subtitles are handed over instead of being removed
                    response = ToolResult.incomplete(
                            archive(input, List.of(e.originalSrt(), e.originalVtt())), e.getMessage());
                }
                succeeded = true;
                ctx.logger().info("subtitles of {} written to {}", input.getFileName(), request.outputDir());
                return response;
            } catch (SubtitleException e) {
                throw new ToolException(e.getMessage(), e);
            } finally {
                delete(succeeded ? runDir.resolve("input") : runDir);
            }
        });
    }

    private static String translateTo(Map<String, Object> in) {
        if (!"true".equalsIgnoreCase(String.valueOf(in.get("translate")))) {
            return null;
        }
        var target = in.get("translateTo") == null
                ? ""
                : in.get("translateTo").toString().strip();
        return target.isEmpty() ? SubtitleRequest.DEFAULT_TRANSLATE_TO : target;
    }

    private static SubtitleRequest request(
            Path input, Path outputDir, TranscribeOptions options, boolean mux, String translateTo)
            throws ToolException {
        try {
            return new SubtitleRequest(input, outputDir, options, mux, translateTo);
        } catch (IllegalArgumentException e) {
            throw new ToolException(e.getMessage(), e);
        }
    }

    private CueTranslator translator(Map<String, Object> in) throws ToolException {
        var values = LlmParamUtils.values(in, "");
        LlmChoice choice;
        try {
            choice = llmEnv().requireChoice(
                            LlmParamUtils.ENV_DEFAULT_PREFIX, values[0], values[1], values[2], values[3]);
        } catch (IllegalArgumentException e) {
            throw new ToolException("Invalid LLM: " + e.getMessage(), e);
        }
        try {
            return translators.apply(choice, llmEnv().lookup());
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw new ToolException(
                    "Incomplete LLM configuration: " + e.getMessage() + ". " + llmEnv().configHint(), e);
        }
    }

    private LlmEnv llmEnv() {
        var current = llmEnv;
        if (current == null) {
            current = LlmEnv.of(Path.of(System.getProperty("java.io.tmpdir"), "subtitle"));
            llmEnv = current;
        }
        return current;
    }

    private static TranscribeOptions options(Object language) throws ToolException {
        try {
            return new TranscribeOptions(language == null ? null : language.toString());
        } catch (IllegalArgumentException e) {
            throw new ToolException(e.getMessage(), e);
        }
    }

    private static Path existingVideo(String path) throws ToolException {
        Path video;
        try {
            video = Path.of(path);
        } catch (InvalidPathException e) {
            throw new ToolException("Invalid video path: " + path, e);
        }
        if (!video.isAbsolute()) {
            throw new ToolException("The video path must be absolute: " + path);
        }
        if (!Files.isRegularFile(video)) {
            throw new ToolException("Video file not found: " + path);
        }
        return video;
    }

    // checked up front so that a missing tool does not surface only after the audio of a long video was extracted
    private SubtitleConfig config() throws ToolException {
        var model = env.get(SubtitleConfig.ENV_WHISPER_MODEL);
        if (model == null || model.isBlank()) {
            throw new ToolException(
                    "Set " + SubtitleConfig.ENV_WHISPER_MODEL + " to a whisper.cpp model file and restart Dev Desk");
        }
        SubtitleConfig config;
        try {
            config = SubtitleConfig.fromEnv(env);
        } catch (IllegalArgumentException e) {
            throw new ToolException(e.getMessage(), e);
        }
        if (!Files.isRegularFile(config.whisperModel())) {
            throw new ToolException("Whisper model file not found: " + config.whisperModel() + " (check "
                    + SubtitleConfig.ENV_WHISPER_MODEL + ")");
        }
        requireBinary(config, config.ffmpegPath(), "-version", SubtitleConfig.ENV_FFMPEG_PATH);
        requireBinary(config, config.ffprobePath(), "-version", SubtitleConfig.ENV_FFPROBE_PATH);
        requireBinary(config, config.whisperCliPath(), "--help", SubtitleConfig.ENV_WHISPER_CLI_PATH);
        return config;
    }

    private void requireBinary(SubtitleConfig config, String binary, String argument, String envName)
            throws ToolException {
        try {
            runner.run(List.of(binary, argument), config.timeout());
        } catch (SubtitleException e) {
            throw new ToolException("Cannot run " + binary + ": install it or set " + envName, e);
        }
    }

    private static Path createRunDir(ToolContext ctx) throws IOException {
        var runs = Files.createDirectories(ctx.dataDir().toAbsolutePath().resolve("runs"));
        return Files.createTempDirectory(runs, LocalDateTime.now().format(RUN_NAME));
    }

    private static Path save(ToolFile upload, Path directory) throws IOException, ToolException {
        var filename = upload.filename();
        var name = filename.substring(Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\')) + 1);
        if (name.isBlank() || name.equals(".") || name.equals("..")) {
            throw new ToolException("Invalid file name: " + filename);
        }
        Files.createDirectories(directory);
        return Files.write(directory.resolve(name), upload.content());
    }

    private ToolResult response(Path input, SubtitleResult result, SubtitleRequest request) throws IOException {
        var files = new ArrayList<>(List.of(result.srt(), result.vtt()));
        if (result.translation() != null) {
            files.add(result.translatedSrt());
            files.add(result.translatedVtt());
        }
        var message = "Files are in " + result.srt().getParent();
        var muxed = result.muxedVideo();
        if (muxed != null) {
            var size = Files.size(muxed);
            for (var file : files) {
                size += Files.size(file);
            }
            if (size <= maxDownloadBytes) {
                files.add(muxed);
            } else {
                message = "The subtitled video is too large to download here, take it from " + muxed;
            }
        }
        if (request.translateTo() != null && result.translation() == null) {
            message = "Translation skipped: no speech detected or it is already in the target language. " + message;
        }
        var archive = archive(input, files);
        if (request.mux() && muxed == null) {
            return ToolResult.incomplete(archive, "No speech detected: the video was not muxed. " + message);
        }
        return new ToolResult(true, archive, message);
    }

    private static ToolFile archive(Path input, List<Path> files) throws IOException {
        var fileName = input.getFileName().toString();
        var dot = fileName.lastIndexOf('.');
        return new ToolFile(
                (dot > 0 ? fileName.substring(0, dot) : fileName) + "-subtitles.zip", "application/zip", zip(files));
    }

    private static byte[] zip(List<Path> files) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var out = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
            // video is already compressed, deflating it again only costs time
            out.setLevel(Deflater.NO_COMPRESSION);
            for (var file : files) {
                out.putNextEntry(new ZipEntry(file.getFileName().toString()));
                Files.copy(file, out);
                out.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    // only ever called with folders of the current run, never with the input of a path request
    private static void delete(Path directory) {
        if (!Files.exists(directory)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            for (var path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException ignored) {
            // best-effort cleanup, the result of the run matters more
        }
    }
}
