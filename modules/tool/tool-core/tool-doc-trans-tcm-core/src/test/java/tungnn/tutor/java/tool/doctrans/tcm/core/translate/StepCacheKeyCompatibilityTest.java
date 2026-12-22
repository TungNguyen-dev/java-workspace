package tungnn.tutor.java.tool.doctrans.tcm.core.translate;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.ai.advisor.cache.CacheKeyUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;
import tungnn.tutor.java.tool.doctrans.core.glossary.GlossaryEntry;

class StepCacheKeyCompatibilityTest {

    private static final String GLOSSARY_TEXT =
            "Glossary[entries=[GlossaryEntry[source=石膏, target=thạch cao, context=null]]]";

    @TempDir
    Path dir;

    private MarkdownDocument source() throws IOException {
        return SourceMarkdownUtils.toMarkdown(Files.writeString(dir.resolve("book.md"), "# 清热剂\n\n石膏\n"));
    }

    @Test
    void shouldKeepTheLlmStepCacheKey() throws IOException {
        var translator = new LlmMarkdownTranslator((system, user) -> "");
        var glossary = new Glossary(List.of(new GlossaryEntry("石膏", "thạch cao")));

        assertThat(translator.cacheKey(LanguageCode.VI, glossary, source()))
                .isEqualTo(CacheKeyUtils.sha256(
                        translator.translationPrompt(LanguageCode.VI), "VI", GLOSSARY_TEXT, source().toMarkdown()));
    }

    @Test
    void shouldKeepTheSkillStepCacheKey() throws IOException {
        var translator =
                new ClaudeSkillTranslator((skillName, prompt, system, workDir) -> null, "my-skill", null, "model");

        assertThat(translator.cacheKey(LanguageCode.VI, null, source()))
                .isEqualTo(CacheKeyUtils.sha256(translator.fingerprint(), "VI", source().toMarkdown()));
        assertThat(translator.cacheKey(
                        LanguageCode.VI, new Glossary(List.of(new GlossaryEntry("石膏", "thạch cao"))), source()))
                .isNotEqualTo(translator.cacheKey(LanguageCode.VI, null, source()));
    }
}
