package tungnn.tutor.java.tool.doctrans.tcm.core.glossary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.doctrans.core.glossary.GlossaryEntry;

class DirectoryGlossarySourceTest {

    @TempDir
    Path dir;

    private void write(String name, String content) throws IOException {
        var file = dir.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    @Test
    void shouldLoadNestedFilesInPathOrderSoTheLaterOneWins() throws IOException {
        write("a.csv", "source,target\n麻黄,first\n桂枝,Quế chi\n");
        write("b/terms.tsv", "source\ttarget\n麻黄\tMa hoàng\n");
        write("c.MD", "| source | target |\n| --- | --- |\n| 甘草 | Cam thảo |\n");

        var loaded = new DirectoryGlossarySource(dir).load();

        assertThat(loaded.entries())
                .extracting(GlossaryEntry::source, GlossaryEntry::target)
                .containsExactly(tuple("桂枝", "Quế chi"), tuple("麻黄", "Ma hoàng"), tuple("甘草", "Cam thảo"));
    }

    @Test
    void shouldIgnoreHiddenAndUnsupportedFiles() throws IOException {
        write(".hidden.csv", "source,target\n麻黄,x\n");
        write(".git/terms.csv", "source,target\n桂枝,x\n");
        write("notes.txt", "甘草");

        assertThat(new DirectoryGlossarySource(dir).load().isEmpty()).isTrue();
    }

    @Test
    void shouldRejectAMissingDirectory() {
        var source = new DirectoryGlossarySource(dir.resolve("missing"));

        assertThatThrownBy(source::load)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(GlossarySourceUtils.ENV_GLOSSARY_DIR);
    }

    @Test
    void shouldReadTheDirectoryFromTheEnvironment() {
        assertThat(GlossarySourceUtils.glossaryDir(key -> "  ")).isNull();
        assertThat(GlossarySourceUtils.glossaryDir(key -> " " + dir + " ")).isEqualTo(dir);
    }

    @Test
    void shouldLetTheSingleFileOverrideTheDirectory() throws IOException {
        write("dir/a.csv", "source,target\n麻黄,from directory\n");
        write("single.csv", "source,target\n麻黄,from file\n");
        var file = new FileGlossarySource(dir.resolve("single.csv"));

        var loaded = GlossarySourceUtils.userSource(dir.resolve("dir"), file).load();

        assertThat(loaded.entries()).extracting(GlossaryEntry::target).containsExactly("from file");
        assertThat(GlossarySourceUtils.userSource(null, file)).isSameAs(file);
        assertThat(GlossarySourceUtils.userSource(null, null)).isNull();
    }
}
