package tungnn.tutor.java.tool.crawler.output;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.obsidian.cli.CommandResult;
import tungnn.tutor.java.obsidian.cli.ObsidianCli;
import tungnn.tutor.java.obsidian.config.ObsidianConfig;
import tungnn.tutor.java.obsidian.note.NoteService;
import tungnn.tutor.java.obsidian.template.TemplateService;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;

class ObsidianCrawlResultWriterTest {

    @TempDir
    Path vault;

    private final List<List<String>> calls = new ArrayList<>();

    private ObsidianCrawlResultWriter writer(String folder, String createdOutput) {
        var cli = new ObsidianCli(new ObsidianConfig(Path.of("obs"), "V", Duration.ofSeconds(1)), command -> {
            calls.add(command);
            return command.contains("template:read")
                    ? new CommandResult(0, "---\nsource:\n---\n# T\n\n## References\n", "")
                    : new CommandResult(0, createdOutput, "");
        });
        var notes = new NoteService(cli);
        return new ObsidianCrawlResultWriter(
                new TemplateService(cli, notes, () -> vault, null), notes, () -> vault, folder, "Technical/Web Clip");
    }

    @Test
    void createsNoteThenWritesBodyDirectly() throws Exception {
        Files.createDirectories(vault.resolve("Clips"));
        var success = new WebCrawler.Result.Success("https://a.com", "Foo: Bar", "println(\"a\\n\");");

        var saved = writer("Clips", "Created: Clips/Foo Bar.md").write(success);

        assertThat(saved).isEqualTo("Clips/Foo Bar.md");
        assertThat(calls.getFirst()).contains("template:read", "name=Technical/Web Clip", "title=Foo: Bar", "resolve");
        assertThat(calls.get(1)).contains("create", "path=Clips/Foo Bar.md");
        assertThat(calls.get(1)).noneMatch(arg -> arg.startsWith("content="));
        assertThat(Files.readString(vault.resolve("Clips/Foo Bar.md")))
                .contains("source: \"https://a.com\"")
                .contains("println(\"a\\n\");")
                .contains("- [Foo: Bar](https://a.com)");
    }

    @Test
    void usesPathReportedByCliWhenNameIsSuffixed() throws Exception {
        var success = new WebCrawler.Result.Success("u", "T", "body");

        var saved = writer("", "Created: T 1.md").write(success);

        assertThat(saved).isEqualTo("T 1.md");
        assertThat(calls.get(1)).contains("path=T.md");
        assertThat(Files.exists(vault.resolve("T 1.md"))).isTrue();
    }

    @Test
    void inFolderAppendsSubfolderAndPrefix() throws Exception {
        Files.createDirectories(vault.resolve("Clips/Course"));
        var success = new WebCrawler.Result.Success("u", "T", "body");

        var saved = writer("Clips", "Created: Clips/Course/01 - T.md")
                .inFolder("Course")
                .write(success, "01 - ");

        assertThat(saved).isEqualTo("Clips/Course/01 - T.md");
        assertThat(calls.get(1)).contains("path=Clips/Course/01 - T.md");
    }
}
