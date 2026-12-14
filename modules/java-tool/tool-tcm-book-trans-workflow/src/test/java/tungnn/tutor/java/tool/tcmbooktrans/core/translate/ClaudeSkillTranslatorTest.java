package tungnn.tutor.java.tool.tcmbooktrans.core.translate;

import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationRequest;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;

class ClaudeSkillTranslatorTest {

    @TempDir
    Path dir;

    private static ClaudeCliResult answer(String text) {
        return new ClaudeCliResult(text, "end_turn", 0.1, 1, 2, 0, 0, 0);
    }

    private MarkdownDocument source() throws IOException {
        var file = Files.writeString(dir.resolve("book.md"), "# 清热剂\n");
        return SourceMarkdownUtils.toMarkdown(file);
    }

    private static ClaudeSkillTranslator writing(String fileName, String instructions, ArrayList<String> prompts) {
        return new ClaudeSkillTranslator(
                (skillName, prompt, system, workDir) -> {
                    prompts.add((skillName == null ? "" : "/" + skillName + " ") + prompt);
                    try {
                        Files.writeString(workDir.resolve(fileName), "# Bài thuốc thanh nhiệt\n");
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    return answer("done");
                },
                "my-skill",
                instructions,
                "model");
    }

    @Test
    void shouldCallTheSkillAndReadTheRequestedFile() throws IOException {
        var prompts = new ArrayList<String>();
        var workDir = dir.resolve("work");

        var translation = writing("translated.md", null, prompts).translate(source(), LanguageCode.VI, workDir);

        assertThat(translation.document().toMarkdown()).contains("Bài thuốc thanh nhiệt");
        assertThat(prompts)
                .singleElement()
                .asString()
                .startsWith("/my-skill " + workDir.resolve("source.md"))
                .contains("Vietnamese", workDir.resolve("translated.md").toString());
        assertThat(workDir.resolve("source.md")).content().contains("清热剂");
    }

    @Test
    void shouldReadTheFileNamedByTheSkillItself() throws IOException {
        var translator = writing("source_ban_dich_tieng_Viet.md", null, new ArrayList<>());

        var translation = translator.translate(source(), LanguageCode.VI, dir.resolve("work"));

        assertThat(translation.document().toMarkdown()).contains("Bài thuốc thanh nhiệt");
    }

    @Test
    void shouldNotUseASlashCommandWhenTheSkillFileIsGiven() throws IOException {
        var prompts = new ArrayList<String>();

        writing("translated.md", "SKILL", prompts).translate(source(), LanguageCode.VI, dir.resolve("work"));

        assertThat(prompts)
                .singleElement()
                .asString()
                .doesNotContain("/my-skill")
                .contains("system prompt");
    }

    @Test
    void shouldFailWithTheAnswerWhenNoTranslationIsWritten() throws IOException {
        var translator = new ClaudeSkillTranslator(
                (skillName, prompt, system, workDir) -> answer("Unknown command"), "my-skill", null, "model");
        var source = source();

        assertThatThrownBy(() -> translator.translate(source, LanguageCode.VI, dir.resolve("work")))
                .isInstanceOf(IOException.class)
                .hasMessageContaining("wrote no translation")
                .hasMessageContaining("Unknown command");
    }

    @Test
    void shouldRejectABadTimeout() {
        var env = Map.of(ClaudeSkillTranslator.TIMEOUT_SECONDS_ENV, "soon");

        assertThatThrownBy(() -> ClaudeSkillTranslator.fromEnv(env::get))
                .hasMessageContaining(ClaudeSkillTranslator.TIMEOUT_SECONDS_ENV);
    }

    @Test
    void shouldTakeTheModelFromTheArgumentsThenTheSkillEnvThenTheCliEnv() {
        var cli = Map.of("CLAUDE_CLI_MODEL", "haiku", "CLAUDE_CLI_EFFORT", "low");
        var skill = Map.of(
                "CLAUDE_CLI_MODEL",
                "haiku",
                "CLAUDE_CLI_EFFORT",
                "low",
                ClaudeSkillTranslator.MODEL_ENV,
                "sonnet",
                ClaudeSkillTranslator.EFFORT_ENV,
                "high");

        assertThat(ClaudeSkillTranslator.fromEnv(cli::get).modelKey()).contains("claude-skill|haiku@low");
        assertThat(ClaudeSkillTranslator.fromEnv(skill::get).modelKey()).contains("claude-skill|sonnet@high");
        assertThat(ClaudeSkillTranslator.fromEnv(skill::get, "opus", null).modelKey())
                .contains("claude-skill|opus@high");
        assertThat(ClaudeSkillTranslator.fromEnv(skill::get, "opus", "max").modelKey())
                .contains("claude-skill|opus@max");
    }

    @Test
    void shouldRejectAnUnknownEffort() {
        var env = Map.of(ClaudeSkillTranslator.EFFORT_ENV, "turbo");

        assertThatThrownBy(() -> ClaudeSkillTranslator.fromEnv(env::get))
                .hasMessageContaining(ClaudeSkillTranslator.EFFORT_ENV);
        assertThatThrownBy(() -> ClaudeSkillTranslator.fromEnv(Map.<String, String>of()::get, "opus", "turbo"))
                .hasMessageContaining("turbo");
    }

    @Test
    void shouldIgnoreTheGenericTurnLimit() {
        var env = Map.of("CLAUDE_CLI_MAX_TURNS", "0");

        assertThatCode(() -> ClaudeSkillTranslator.fromEnv(env::get)).doesNotThrowAnyException();
    }

    @Test
    void shouldTranslateTheSourceFileIntoTheRequestedPath() throws IOException {
        var workDir = Files.createDirectories(dir.resolve("work"));
        var source = Files.writeString(workDir.resolve("source.md"), "# 清热剂\n");
        var output = workDir.resolve("translated.md");
        var translator = writing("source_ban_dich_tieng_Viet.md", null, new ArrayList<>());

        var result = translator.translate(new DocumentTranslationRequest.Single(
                new DocumentTranslationRequest.DocumentSource(source), LanguageCode.VI, null, null, output));

        assertThat(result).isInstanceOfSatisfying(DocumentTranslationResult.Success.class, success -> {
            assertThat(success.translatedDocument().path()).isEqualTo(output);
            assertThat(success.artifacts()).containsEntry("claude_skill_report.md", "done");
            assertThat(success.usage()).startsWith("cost $0.1000");
        });
        assertThat(output).content().isEqualTo("# Bài thuốc thanh nhiệt\n");
    }
}
