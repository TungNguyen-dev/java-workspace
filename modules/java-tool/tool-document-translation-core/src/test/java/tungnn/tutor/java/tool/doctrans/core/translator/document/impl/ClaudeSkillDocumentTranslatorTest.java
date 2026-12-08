package tungnn.tutor.java.tool.doctrans.core.translator.document.impl;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationResult;

class ClaudeSkillDocumentTranslatorTest {

    private static final byte[] BINARY = {'P', 'K', 3, 4, (byte) 0xff, (byte) 0xfe};

    @TempDir
    Path dir;

    private static ClaudeCliResult answer(String text, int denials) {
        return new ClaudeCliResult(text, "end_turn", 0.1, 1, 2, 0, 0, 0, denials);
    }

    private static ClaudeSkillDocumentTranslator writing(String fileName, byte[] content, List<String> prompts) {
        return new ClaudeSkillDocumentTranslator(
                (prompt, system, workDir) -> {
                    prompts.add(prompt);
                    try {
                        Files.write(workDir.resolve(fileName), content);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    return answer("done", 0);
                },
                "my-skill",
                null,
                "set X");
    }

    private DocumentTranslationResult translate(ClaudeSkillDocumentTranslator translator, String fileName)
            throws IOException {
        var source = Files.writeString(dir.resolve(fileName), "source");
        return translator.translate(new DocumentTranslationRequest.Single(
                new DocumentTranslationRequest.DocumentSource(source),
                LanguageCode.VI,
                null,
                null,
                dir.resolve("out-" + fileName)));
    }

    @Test
    void shouldTranslateABinaryDocxNamedByTheSkill() throws IOException {
        var prompts = new ArrayList<String>();

        var result = translate(writing("book_ban_dich_vi.docx", BINARY, prompts), "book.docx");

        assertThat(result).isInstanceOf(DocumentTranslationResult.Success.class);
        assertThat(dir.resolve("out-book.docx")).hasBinaryContent(BINARY);
        assertThat(prompts)
                .singleElement()
                .asString()
                .startsWith("/my-skill ")
                .contains("translated document", "translated.docx");
    }

    @Test
    void shouldAcceptAMarkdownOutputForATextInput() throws IOException {
        var result = translate(writing("book_ban_dich_vi.md", "ok".getBytes(), new ArrayList<>()), "book.txt");

        assertThat(result).isInstanceOf(DocumentTranslationResult.Success.class);
        assertThat(dir.resolve("out-book.txt")).hasContent("ok");
    }

    @Test
    void shouldNotTakeTheInputAsTheTranslation() throws IOException {
        var translator = new ClaudeSkillDocumentTranslator(
                (prompt, system, workDir) -> answer("x".repeat(600), 0), "my-skill", null, "set X");

        var result = translate(translator, "translated.md");

        assertThat(result)
                .isInstanceOfSatisfying(
                        DocumentTranslationResult.Failure.class,
                        failure -> assertThat(failure.error().message())
                                .contains("wrote no translation", "set X")
                                .endsWith("x..."));
    }

    @Test
    void shouldReportDeniedToolCalls() throws IOException {
        var translator = new ClaudeSkillDocumentTranslator(
                (prompt, system, workDir) -> {
                    try {
                        Files.writeString(workDir.resolve("translated.md"), "ok");
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    return answer("done", 2);
                },
                "my-skill",
                null,
                "set X");

        var result = translate(translator, "book.md");

        assertThat(result)
                .isInstanceOfSatisfying(
                        DocumentTranslationResult.Success.class,
                        success -> assertThat(success.details())
                                .anyMatch(detail -> detail.contains("2 tool calls were denied")));
    }
}
