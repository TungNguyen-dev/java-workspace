package tungnn.tutor.java.tool.crawler.output;

import java.nio.file.Path;
import tungnn.tutor.java.foundation.io.filesystem.FileNameUtils;
import tungnn.tutor.java.foundation.io.filesystem.FileUtils;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;

public class FileCrawlResultWriter implements CrawlResultWriter {

    private final Path out;

    public FileCrawlResultWriter(Path out) {
        this.out = out;
    }

    @Override
    public String write(WebCrawler.Result.Success success, String namePrefix) {
        FileUtils.createDirectories(out);
        var file = out.resolve(namePrefix + FileNameUtils.sanitize(success.title()) + ".md");
        FileUtils.writeString(
                file, "# %s%n%nSource: %s%n%n%s".formatted(success.title(), success.url(), success.content()));
        return file.toString();
    }

    @Override
    public CrawlResultWriter inFolder(String subfolder) {
        return new FileCrawlResultWriter(out.resolve(FileNameUtils.sanitize(subfolder)));
    }
}
