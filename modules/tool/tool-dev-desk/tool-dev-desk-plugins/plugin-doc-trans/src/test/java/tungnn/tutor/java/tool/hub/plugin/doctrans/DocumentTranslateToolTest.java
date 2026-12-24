package tungnn.tutor.java.tool.hub.plugin.doctrans;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.translator.document.impl.ClaudeSkillDocumentTranslator;

class DocumentTranslateToolTest {

    private final Path jobDir = Path.of("jobs", "1").toAbsolutePath();

    private DocumentTranslationResult.Success success(String report) {
        return new DocumentTranslationResult.Success(
                new DocumentTranslationResult.TranslatedDocument(jobDir.resolve("out.md")),
                TranslationStats.NONE,
                List.of("Claude CLI: cost $0.1", "Skill report: claude_skill_report.md"),
                Map.of(ClaudeSkillDocumentTranslator.SKILL_REPORT, report),
                "cost $0.1");
    }

    @Test
    void shouldAppendTheSkillReportWithoutJobPaths() {
        var message = DocumentTranslateTool.skillMessage(
                "Done", success("Saved to " + jobDir.resolve("translated.md") + "\n- one doubt\n"));

        assertThat(message)
                .isEqualTo("Done. Claude CLI: cost $0.1.\n\nSkill report:\nSaved to translated.md\n- one doubt");
    }

    @Test
    void shouldOmitABlankReportAndCutALongOne() {
        assertThat(DocumentTranslateTool.skillMessage("Done", success(" "))).isEqualTo("Done. Claude CLI: cost $0.1.");
        assertThat(DocumentTranslateTool.skillMessage("Done", success("x".repeat(9000))))
                .endsWith("(report truncated)")
                .hasSizeLessThan(DocumentTranslateTool.MAX_REPORT_CHARS + 200);
    }

    @Test
    void shouldOfferTheListedProvidersAndTheSkillForDocuments() {
        var provider = new DocumentTranslateTool()
                .params().stream()
                        .filter(p -> p.name().equals("provider"))
                        .findFirst()
                        .orElseThrow();
        var text = new TextTranslateTool()
                .params().stream()
                        .filter(p -> p.name().equals("provider"))
                        .findFirst()
                        .orElseThrow();
        var skill = new DocumentTranslateTool()
                .params().stream()
                        .filter(p -> p.name().equals("skill"))
                        .findFirst()
                        .orElseThrow();

        assertThat(provider.type()).startsWith("enum:").contains("claude-chat", "claude-skill", "dummy");
        assertThat(text.type()).contains("claude-chat", "dummy").doesNotContain("claude-skill");
        assertThat(skill.visibleWhen()).isEqualTo("provider=claude-skill");
        assertThat(skill.type()).isEqualTo("string");
    }
}
