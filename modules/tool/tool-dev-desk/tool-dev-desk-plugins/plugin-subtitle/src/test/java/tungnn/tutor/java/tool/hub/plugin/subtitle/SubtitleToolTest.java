package tungnn.tutor.java.tool.hub.plugin.subtitle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.llm.LlmCatalogUtils;
import tungnn.tutor.java.tool.llm.LlmChoice;
import tungnn.tutor.java.tool.subtitle.core.Cue;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.Transcript;
import tungnn.tutor.java.tool.subtitle.core.process.CommandResult;
import tungnn.tutor.java.tool.subtitle.core.process.CommandRunner;
import tungnn.tutor.java.tool.subtitle.core.translate.CueTranslator;

class SubtitleToolTest {

    private static final String SPEECH = """
        {"result":{"language":"en"},"transcription":[{"offsets":{"from":0,"to":1000},"text":"Hello"}]}\
        """;

    @TempDir
    Path dir;

    private final FakeRunner runner = new FakeRunner();
    private Map<String, String> env;
    private Path input;
    private Path data;
    private final List<LlmChoice> choices = new ArrayList<>();
    private CueTranslator translator = (source, target) -> new Transcript(
            target,
            source.cues().stream()
                    .map(cue -> new Cue(cue.start(), cue.end(), "translated"))
                    .toList());

    @BeforeEach
    void prepare() throws IOException {
        var model = Files.writeString(dir.resolve("model.bin"), "model");
        env = Map.of("SUBTITLE_WHISPER_MODEL", model.toString());
        input = Files.createDirectory(dir.resolve("videos"));
        data = dir.resolve("data");
    }

    private ToolResult run(Map<String, Object> in) throws ToolException {
        return run(env, 1_000_000, in);
    }

    private ToolResult run(Map<String, String> environment, long limit, Map<String, Object> in) throws ToolException {
        return new SubtitleTool(environment, runner, limit, (choice, lookup) -> {
                    choices.add(choice);
                    return translator;
                })
                .execute(context(), in);
    }

    private ToolContext context() {
        return new ToolContext() {
            @Override
            public Logger logger() {
                return LoggerFactory.getLogger(SubtitleToolTest.class);
            }

            @Override
            public Path dataDir() {
                return data;
            }
        };
    }

    private Path video(String name) throws IOException {
        return Files.writeString(input.resolve(name), "video");
    }

    private static List<String> entries(ToolResult result) throws IOException {
        var names = new ArrayList<String>();
        var content = ((ToolFile) result.data()).content();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                names.add(entry.getName());
            }
        }
        return names;
    }

    private List<Path> files(Path root) throws IOException {
        if (!Files.exists(root)) {
            return List.of();
        }
        try (Stream<Path> paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile).toList();
        }
    }

    @Test
    void writesOutputsToTheDataFolderAndLeavesTheInputFolderAlone() throws Exception {
        var video = video("talk.mp4");
        var neighbour = Files.writeString(input.resolve("talk.en.srt"), "mine");

        var result = run(Map.of("path", video.toString()));

        assertThat(((ToolFile) result.data()).filename()).isEqualTo("talk-subtitles.zip");
        assertThat(entries(result)).containsExactly("talk.en.srt", "talk.en.vtt", "talk.subtitled.mp4");
        assertThat(files(input)).containsExactlyInAnyOrder(video, neighbour);
        assertThat(neighbour).hasContent("mine");
        assertThat(video).hasContent("video");
        assertThat(files(data)).hasSize(3);
    }

    @Test
    void acceptsAnUploadAndRemovesItsCopy() throws Exception {
        var upload = new ToolFile("../clip.mkv", "video/x-matroska", new byte[] {1});

        var result = run(Map.of("file", upload, "mux", false));

        assertThat(entries(result)).containsExactly("clip.en.srt", "clip.en.vtt");
        assertThat(files(data))
                .extracting(file -> file.getFileName().toString())
                .containsExactlyInAnyOrder("clip.en.srt", "clip.en.vtt");
    }

    @Test
    void passesTheSpokenLanguageToWhisper() throws Exception {
        run(Map.of("path", video("talk.mp4").toString(), "language", "vi"));

        assertThat(runner.commands)
                .filteredOn(command -> command.contains("-l"))
                .singleElement()
                .satisfies(command -> assertThat(command).containsSequence("-l", "vi"));
    }

    @Test
    void leavesALargeVideoOutOfTheDownload() throws Exception {
        var result = run(env, 1, Map.of("path", video("talk.mp4").toString()));

        assertThat(entries(result)).containsExactly("talk.en.srt", "talk.en.vtt");
        assertThat(result.message()).contains("talk.subtitled.mp4");
    }

    @Test
    void marksTheResultIncompleteWhenNothingIsSaid() throws Exception {
        runner.transcript = "{\"result\":{\"language\":\"en\"},\"transcription\":[]}";

        var result = run(Map.of("path", video("talk.mp4").toString()));

        assertThat(result.incomplete()).isTrue();
        assertThat(entries(result)).containsExactly("talk.en.srt", "talk.en.vtt");
    }

    @Test
    void requiresExactlyOneInput() throws Exception {
        var path = video("talk.mp4").toString();

        assertThatThrownBy(() -> run(Map.of())).hasMessageStartingWith("Provide exactly one");
        assertThatThrownBy(() -> run(Map.of("path", path, "file", new ToolFile("a.mp4", null, null))))
                .hasMessageStartingWith("Provide exactly one");
        assertThatThrownBy(() -> run(Map.of("path", "talk.mp4"))).hasMessageContaining("must be absolute");
        assertThatThrownBy(() -> run(Map.of("path", input.resolve("none.mp4").toString())))
                .hasMessageStartingWith("Video file not found");
        assertThatThrownBy(() -> run(Map.of("path", path, "language", "english")))
                .hasMessage("Invalid language code: english");
    }

    @Test
    void namesTheMissingModelOrBinary() throws Exception {
        var in = Map.<String, Object>of("path", video("talk.mp4").toString());
        var missing = new HashMap<>(env);
        missing.put("SUBTITLE_WHISPER_MODEL", dir.resolve("none.bin").toString());

        assertThatThrownBy(() -> run(Map.of(), 1, in)).hasMessageContaining("Set SUBTITLE_WHISPER_MODEL");
        assertThatThrownBy(() -> run(missing, 1, in)).hasMessageStartingWith("Whisper model file not found");

        runner.missingProgram = "whisper-cli";
        assertThatThrownBy(() -> run(in))
                .isInstanceOf(ToolException.class)
                .hasMessage("Cannot run whisper-cli: install it or set SUBTITLE_WHISPER_CLI_PATH");
        assertThat(files(data)).isEmpty();
    }

    @Test
    void removesTheRunFolderWhenItFails() throws Exception {
        runner.failingProgram = "whisper-cli";
        var upload = new ToolFile("talk.mp4", "video/mp4", new byte[] {1});

        assertThatThrownBy(() -> run(Map.of("file", upload))).hasMessageContaining("whisper.cpp failed");

        try (var runs = Files.list(data.resolve("runs"))) {
            assertThat(runs).isEmpty();
        }
    }

    private Map<String, Object> translating(Path video) {
        return Map.of(
                "path",
                video.toString(),
                "translate",
                true,
                "provider",
                "anthropic",
                "model",
                LlmCatalogUtils.modelKeysByProvider().get("anthropic").getFirst());
    }

    @Test
    void addsTheTranslatedSubtitlesToTheDownload() throws Exception {
        var result = run(translating(video("talk.mp4")));

        assertThat(entries(result))
                .containsExactly("talk.en.srt", "talk.en.vtt", "talk.vi.srt", "talk.vi.vtt", "talk.subtitled.mp4");
        assertThat(choices).extracting(LlmChoice::provider).containsExactly("anthropic");
    }

    @Test
    void countsTheTranslatedSubtitlesAgainstTheDownloadLimit() throws Exception {
        var video = video("talk.mp4");
        run(translating(video));
        var total = 0L;
        for (var file : files(data)) {
            total += Files.size(file);
        }
        data = dir.resolve("other-data");

        assertThat(entries(run(env, total, translating(video)))).contains("talk.subtitled.mp4");
        data = dir.resolve("third-data");
        assertThat(entries(run(env, total - 1, translating(video))))
                .containsExactly("talk.en.srt", "talk.en.vtt", "talk.vi.srt", "talk.vi.vtt");
    }

    @Test
    void skipsTranslationWhenTheVideoIsAlreadyInTheTargetLanguage() throws Exception {
        runner.transcript = SPEECH.replace("\"en\"", "\"vi\"");

        var result = run(translating(video("talk.mp4")));

        assertThat(entries(result)).containsExactly("talk.vi.srt", "talk.vi.vtt", "talk.subtitled.mp4");
        assertThat(result.message()).startsWith("Translation skipped");
        assertThat(result.incomplete()).isFalse();
    }

    @Test
    void handsOverTheOriginalSubtitlesWhenTranslationFails() throws Exception {
        translator = (source, target) -> {
            throw new SubtitleException("boom");
        };

        var result = run(translating(video("talk.mp4")));

        assertThat(result.incomplete()).isTrue();
        assertThat(result.message()).contains("boom");
        assertThat(entries(result)).containsExactly("talk.en.srt", "talk.en.vtt");
        assertThat(files(data)).hasSize(2);
    }

    @Test
    void rejectsBadTranslationSettingsBeforeTranscribing() throws Exception {
        var video = video("talk.mp4");
        var badModel = new HashMap<>(translating(video));
        badModel.put("model", "nope");
        var badTarget = new HashMap<>(translating(video));
        badTarget.put("translateTo", "english");

        assertThatThrownBy(() -> run(badModel)).hasMessageStartingWith("Invalid LLM");
        assertThatThrownBy(() -> run(badTarget)).hasMessage("Invalid target language code: english");
        assertThat(runner.commands).isEmpty();
    }

    @Test
    void needsNoLlmWithoutTranslation() throws Exception {
        run(Map.of("path", video("talk.mp4").toString(), "provider", "nope"));

        assertThat(choices).isEmpty();
    }

    private static final class FakeRunner implements CommandRunner {

        private final List<List<String>> commands = new ArrayList<>();
        private String transcript = SPEECH;
        private String missingProgram;
        private String failingProgram;

        @Override
        public CommandResult run(List<String> command, Duration timeout) {
            var program = command.getFirst();
            if (program.equals(missingProgram)) {
                throw new SubtitleException("Failed to start command: " + program);
            }
            if (command.size() == 2) {
                return new CommandResult(0, "", "");
            }
            commands.add(List.copyOf(command));
            if (program.equals(failingProgram)) {
                return new CommandResult(1, "", "boom");
            }
            try {
                switch (program) {
                    case "ffprobe" -> {
                        var audio = command.contains("a");
                        return new CommandResult(0, audio ? "1\n" : "", "");
                    }
                    case "ffmpeg" -> Files.writeString(Path.of(command.getLast()), "media");
                    default ->
                        Files.writeString(Path.of(command.get(command.indexOf("-of") + 1) + ".json"), transcript);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return new CommandResult(0, "", "");
        }
    }
}
