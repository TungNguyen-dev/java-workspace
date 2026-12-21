package tungnn.tutor.java.obsidian.template;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.obsidian.cli.FakeRunner;
import tungnn.tutor.java.obsidian.cli.ObsidianCli;
import tungnn.tutor.java.obsidian.config.ObsidianConfig;
import tungnn.tutor.java.obsidian.note.NoteService;

class TemplateServiceTest {

    private final FakeRunner runner = new FakeRunner();
    private final ObsidianCli cli =
            new ObsidianCli(new ObsidianConfig(Path.of("obs"), "V", Duration.ofSeconds(1)), runner);
    private final TemplateService templates = new TemplateService(cli, new NoteService(cli), () -> Path.of("."), "T");

    @Test
    void readResolvesTemplateWithTitle() {
        templates.read("Technical/Web Clip", "My Title");

        assertThat(runner.calls.getFirst())
                .contains("template:read", "name=Technical/Web Clip", "title=My Title", "resolve");
    }
}
