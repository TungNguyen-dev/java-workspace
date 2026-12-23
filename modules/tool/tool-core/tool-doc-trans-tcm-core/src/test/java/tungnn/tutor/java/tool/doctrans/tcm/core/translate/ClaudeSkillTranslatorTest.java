package tungnn.tutor.java.tool.doctrans.tcm.core.translate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.ai.provider.LlmEffort;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.skill.LlmSkillResult;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationResult;

class ClaudeSkillTranslatorTest {

    private static final LlmModel OPUS = LlmModel.CLAUDE_OPUS_5_6;

    @TempDir
    Path dir;

    private static LlmSkillResult answer(String text) {
        return new LlmSkillResult(text, 0.1, 1, 2, 0);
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
    void shouldKeepSkillsApartInTheModelKey() {
        var env = Map.<String, String>of();

        assertThat(ClaudeSkillTranslator.fromEnv(env::get, OPUS, null, "dich-sach-dong-y")
                        .modelKey())
                .hasValue("claude-skill|dich-sach-dong-y|" + OPUS.id() + ":medium");
        assertThat(ClaudeSkillTranslator.fromEnv(env::get, OPUS, null, null).modelKey())
                .hasValue("claude-skill|" + OPUS.id() + ":medium");
    }

    @Test
    void shouldRejectABadTimeout() {
        var env = Map.of(ClaudeSkillTranslator.TIMEOUT_SECONDS_ENV, "soon");

        assertThatThrownBy(() -> ClaudeSkillTranslator.fromEnv(env::get, OPUS, null))
                .hasMessageContaining(ClaudeSkillTranslator.TIMEOUT_SECONDS_ENV);
    }

    @Test
    void shouldTakeTheModelAndTheEffortFromTheSettingsOnly() {
        var old = Map.of("CLAUDE_CLI_MODEL", "haiku");

        assertThat(ClaudeSkillTranslator.fromEnv(old::get, OPUS, null).modelKey())
                .contains("claude-skill|" + OPUS.id() + ":medium");
        assertThat(ClaudeSkillTranslator.fromEnv(old::get, OPUS, LlmEffort.MAX).modelKey())
                .contains("claude-skill|" + OPUS.id() + ":max");
    }

    @Test
    void shouldRequireAModel() {
        assertThatThrownBy(() -> ClaudeSkillTranslator.fromEnv(Map.<String, String>of()::get, null, LlmEffort.LOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("claude-skill needs a model");
    }

    @Test
    void shouldIgnoreTheGenericTurnLimit() {
        var env = Map.of("CLAUDE_CLI_MAX_TURNS", "0");

        assertThatCode(() -> ClaudeSkillTranslator.fromEnv(env::get, OPUS, null))
                .doesNotThrowAnyException();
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
