package tungnn.tutor.java.tool.subtitle;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.tool.llm.LlmChoice;
import tungnn.tutor.java.tool.subtitle.core.Cue;
import tungnn.tutor.java.tool.subtitle.core.Transcript;
import tungnn.tutor.java.tool.subtitle.core.translate.CueTranslator;

class SubtitleAppTest {

    @TempDir
    Path dir;

    private final FakeCommandRunner runner = new FakeCommandRunner();
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private final List<LlmChoice> choices = new ArrayList<>();
    private final CueTranslator translator = (source, target) -> new Transcript(
            target,
            source.cues().stream()
                    .map(cue -> new Cue(cue.start(), cue.end(), "translated"))
                    .toList());

    private int run(Map<String, String> env, String... args) {
        return SubtitleApp.run(
                args,
                env,
                runner,
                (choice, lookup) -> {
                    choices.add(choice);
                    return translator;
                },
                new PrintStream(out),
                new PrintStream(err));
    }

    private Map<String, String> env() throws IOException {
        var model = Files.writeString(dir.resolve("model.bin"), "model");
        return Map.of("SUBTITLE_WHISPER_MODEL", model.toString());
    }

    @Test
    void printsCreatedPaths() throws IOException {
        var video = Files.writeString(dir.resolve("talk.mp4"), "video");

        assertThat(run(env(), video.toString(), "--lang", "vi")).isZero();

        assertThat(out.toString(StandardCharsets.UTF_8).lines())
                .containsExactly(
                        dir.resolve("talk.vi.srt").toString(),
                        dir.resolve("talk.vi.vtt").toString(),
                        dir.resolve("talk.subtitled.mp4").toString());
    }

    @Test
    void acceptsModelOptionWithoutEnvAndNoMux() throws IOException {
        var video = Files.writeString(dir.resolve("talk.mp4"), "video");
        var model = Files.writeString(dir.resolve("other.bin"), "model");

        assertThat(run(Map.of(), video.toString(), "--model", model.toString(), "--no-mux"))
                .isZero();

        assertThat(out.toString(StandardCharsets.UTF_8).lines()).hasSize(2);
        assertThat(runner.command("whisper-cli")).contains(model.toString());
    }

    @Test
    void returnsTwoOnUsageErrors() throws IOException {
        var env = env();

        assertThat(run(env)).isEqualTo(2);
        assertThat(run(env, "a.mp4", "b.mp4")).isEqualTo(2);
        assertThat(run(env, "a.mp4", "--lang")).isEqualTo(2);
        assertThat(run(env, "a.mp4", "--unknown")).isEqualTo(2);
        assertThat(run(env, "a.mp4", "--lang", "../x")).isEqualTo(2);
        assertThat(run(Map.of(), "a.mp4")).isEqualTo(2);
        assertThat(run(Map.of("SUBTITLE_WHISPER_MODEL", "m", "SUBTITLE_TIMEOUT_MINUTES", "0"), "a.mp4"))
                .isEqualTo(2);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("Usage:");
    }

    @Test
    void returnsOneOnSubtitleErrors() throws IOException {
        assertThat(run(env(), dir.resolve("none.mp4").toString())).isEqualTo(1);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("Video file not found");
    }

    @Test
    void translatesToVietnameseWithTheModelFromTheEnvironment() throws IOException {
        var video = Files.writeString(dir.resolve("talk.mp4"), "video");
        runner.whisperJson = runner.whisperJson.replace("\"vi\"", "\"en\"");
        var env = new HashMap<>(env());
        env.put("SUBTITLE_LLM_PROVIDER", "anthropic");
        env.put("SUBTITLE_LLM_MODEL", LlmModel.claude()[0].key());

        assertThat(run(env, video.toString(), "--translate")).isZero();

        assertThat(out.toString(StandardCharsets.UTF_8).lines())
                .containsExactly(
                        dir.resolve("talk.en.srt").toString(),
                        dir.resolve("talk.en.vtt").toString(),
                        dir.resolve("talk.vi.srt").toString(),
                        dir.resolve("talk.vi.vtt").toString(),
                        dir.resolve("talk.subtitled.mp4").toString());
        assertThat(choices).extracting(LlmChoice::provider).containsExactly("anthropic");
    }

    @Test
    void takesTheModelFromOptions() throws IOException {
        var video = Files.writeString(dir.resolve("talk.mp4"), "video");
        var model = LlmModel.claude()[0].key();

        assertThat(run(
                        env(),
                        video.toString(),
                        "--translate",
                        "--to",
                        "ja",
                        "--provider",
                        "anthropic",
                        "--llm-model",
                        model))
                .isZero();

        assertThat(choices).extracting(LlmChoice::model).containsExactly(model);
        assertThat(dir.resolve("talk.ja.srt")).exists();
    }

    @Test
    void rejectsBadTranslationArgumentsBeforeTranscribing() throws IOException {
        var env = env();

        assertThat(run(env, "a.mp4", "--to", "en")).isEqualTo(2);
        assertThat(run(env, "a.mp4", "--provider", "anthropic")).isEqualTo(2);
        assertThat(run(env, "a.mp4", "--translate")).isEqualTo(2);
        assertThat(run(env, "a.mp4", "--translate", "--to", "../x")).isEqualTo(2);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("--llm-model");
        assertThat(runner.commands).isEmpty();
    }
}
