package tungnn.tutor.java.tool.doctrans.tcm.core.glossary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.glossary.GlossaryEntry;

class ClasspathGlossarySourceTest {

    @TempDir
    Path dir;

    @Test
    void shouldLoadTheBuiltInGlossary() throws IOException {
        var glossary = ClasspathGlossarySource.defaults().load();

        assertThat(glossary.isEmpty()).isFalse();
        assertThat(glossary.matching("白虎汤")).extracting(GlossaryEntry::target).containsExactly("Bạch hổ thang");
    }

    @Test
    void shouldLoadTheTermsOfTheDongYSkill() throws IOException {
        var glossary = ClasspathGlossarySource.defaults().load();

        assertThat(glossary.matching("正气")).extracting(GlossaryEntry::target).containsExactly("chính khí");
        assertThat(glossary.matching("攻补兼施")).extracting(GlossaryEntry::target).containsExactly("công bổ kiêm thi");
        assertThat(glossary.matching("虚则补之")).extracting(GlossaryEntry::target).containsExactly("hư tắc bổ chi");
    }

    @Test
    void shouldKeepTheBookNameThatContainsTeInsteadOfTranslatingItAsMedicine() throws IOException {
        var glossary = ClasspathGlossarySource.defaults().load();

        assertThat(glossary.matching("《太平惠民和剂局方》"))
                .extracting(GlossaryEntry::target)
                .containsExactly("Thái bình huệ dân hòa tễ cục phương");
    }

    @Test
    void shouldKeepTheCommaOfAQuotedSentenceInsideOneTarget() throws IOException {
        var glossary = ClasspathGlossarySource.defaults().load();

        assertThat(glossary.matching("有形之血不能速生，无形之气所当急固"))
                .singleElement()
                .extracting(GlossaryEntry::target)
                .asString()
                .startsWith("hữu hình chi huyết bất năng tốc sinh, vô hình chi khí");
    }

    @Test
    void shouldUseTheSectionLabelsThatTheLocalizeHeadingsStepWrites() throws IOException {
        var glossary = ClasspathGlossarySource.defaults().load();

        assertThat(glossary.matching("方解")).extracting(GlossaryEntry::target).containsExactly("Giải nghĩa bài thuốc");
        assertThat(glossary.matching("运用")).extracting(GlossaryEntry::target).containsExactly("Vận dụng lâm sàng");
        assertThat(glossary.matching("附方"))
                .extracting(GlossaryEntry::target)
                .containsExactly("Các bài thuốc biến phương gia giảm");
    }

    @Test
    void shouldLoadTheGlossariesOfTheSubFolders() throws IOException {
        var glossary = ClasspathGlossarySource.defaults().load();

        assertThat(glossary.matching("三拗汤")).extracting(GlossaryEntry::target).containsExactly("Tam ẩu thang");
        assertThat(glossary.matching("伤寒论")).extracting(GlossaryEntry::target).containsExactly("Thương hàn luận");
    }

    @Test
    void shouldLoadTheGlossaryDirectoryInsideAJar() throws IOException {
        var jar = dir.resolve("glossaries.jar");
        try (var out = new JarOutputStream(Files.newOutputStream(jar))) {
            addEntry(out, "jar-glossary/glossary.csv", "source,target\n麻黄,first\n桂枝,Quế chi\n");
            addEntry(out, "jar-glossary/sub/more.csv", "\uFEFFsource,target\n麻黄,Ma hoàng\n");
            addEntry(out, "jar-glossary/.hidden/terms.csv", "source,target\n甘草,x\n");
            addEntry(out, "jar-glossary/notes.txt", "甘草");
        }
        var thread = Thread.currentThread();
        var original = thread.getContextClassLoader();
        try (var loader = new URLClassLoader(new URL[] {jar.toUri().toURL()}, null)) {
            thread.setContextClassLoader(loader);

            var glossary = new ClasspathGlossarySource("jar-glossary").load();

            assertThat(glossary.entries())
                    .extracting(GlossaryEntry::source, GlossaryEntry::target)
                    .containsExactly(tuple("桂枝", "Quế chi"), tuple("麻黄", "Ma hoàng"));
        } finally {
            thread.setContextClassLoader(original);
        }
    }

    @Test
    void shouldLetTheExternalDirectoryOverrideTheBuiltInGlossary() throws IOException {
        Files.writeString(dir.resolve("mine.csv"), "source,target\n三拗汤,mine\n");
        var source = GlossarySourceUtils.forTarget(LanguageCode.VI, GlossarySourceUtils.userSource(dir, null));

        var glossary = source.load();

        assertThat(glossary.matching("三拗汤")).extracting(GlossaryEntry::target).containsExactly("mine");
        assertThat(glossary.matching("伤寒论")).extracting(GlossaryEntry::target).containsExactly("Thương hàn luận");
    }

    private static void addEntry(JarOutputStream out, String name, String content) throws IOException {
        out.putNextEntry(new JarEntry(name));
        out.write(content.getBytes(StandardCharsets.UTF_8));
        out.closeEntry();
    }

    @Test
    void shouldFailOnAMissingResource() {
        assertThatThrownBy(() -> new ClasspathGlossarySource("glossary/none.csv").load())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not found");
    }

    @Test
    void shouldMergeSourcesSoTheLaterOneWins() throws IOException {
        var mine = dir.resolve("mine.csv");
        Files.writeString(mine, "source,target\n石膏,Gypsum\n");
        var composite =
                new CompositeGlossarySource(List.of(ClasspathGlossarySource.defaults(), new FileGlossarySource(mine)));

        var glossary = composite.load();

        assertThat(glossary.matching("石膏")).extracting(GlossaryEntry::target).containsExactly("Gypsum");
        assertThat(glossary.matching("知母")).isNotEmpty();
        assertThat(composite.describe()).contains("built-in").contains("mine.csv");
    }
}
