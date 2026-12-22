package tungnn.tutor.java.tool.crawler.output;

import java.nio.file.Path;
import java.util.function.Supplier;
import tungnn.tutor.java.foundation.io.filesystem.FileUtils;
import tungnn.tutor.java.obsidian.Obsidian;
import tungnn.tutor.java.obsidian.note.NoteService;
import tungnn.tutor.java.obsidian.template.TemplateService;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;

public class ObsidianCrawlResultWriter implements CrawlResultWriter {

    private final TemplateService templates;
    private final NoteService notes;
    private final Supplier<Path> vaultRoot;
    private final String folder;
    private final String template;

    public ObsidianCrawlResultWriter(
            TemplateService templates, NoteService notes, Supplier<Path> vaultRoot, String folder, String template) {
        this.templates = templates;
        this.notes = notes;
        this.vaultRoot = vaultRoot;
        this.folder = folder == null ? "" : folder.strip();
        this.template = template;
    }

    public static ObsidianCrawlResultWriter fromEnv(String folder, String template) {
        var obsidian = Obsidian.fromEnv();
        return new ObsidianCrawlResultWriter(
                obsidian.templates(), obsidian.notes(), obsidian.vault()::root, folder, template);
    }

    @Override
    public CrawlResultWriter inFolder(String subfolder) {
        var sub = WebClipUtils.noteName(subfolder);
        return new ObsidianCrawlResultWriter(
                templates, notes, vaultRoot, folder.isEmpty() ? sub : folder + "/" + sub, template);
    }

    @Override
    public String write(WebCrawler.Result.Success success, String namePrefix) {
        var name = namePrefix + WebClipUtils.noteName(success.title()) + ".md";
        var path = folder.isEmpty() ? name : folder + "/" + name;
        var markdown = WebClipUtils.render(
                templates.read(template, success.title()), success.title(), success.url(), success.content());

        // The CLI turns a literal "\n" or "\t" in content into control characters, which corrupts code blocks, so the
        // CLI only creates the note and the body is written to the file directly
        var actualPath = notes.createEmpty(path);
        FileUtils.writeString(vaultRoot.get().resolve(actualPath), markdown);
        return actualPath;
    }
}
