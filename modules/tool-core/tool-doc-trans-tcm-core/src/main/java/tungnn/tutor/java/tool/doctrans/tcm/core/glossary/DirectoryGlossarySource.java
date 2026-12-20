package tungnn.tutor.java.tool.doctrans.tcm.core.glossary;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;

public final class DirectoryGlossarySource implements GlossarySource {

    private final Path directory;

    public DirectoryGlossarySource(Path directory) {
        this.directory = Objects.requireNonNull(directory, "directory must not be null");
    }

    @Override
    public String describe() {
        return "directory " + directory.getFileName();
    }

    @Override
    public Glossary load() throws IOException {
        if (!Files.isDirectory(directory)) {
            throw new IllegalArgumentException("Glossary directory not found: " + directory.toAbsolutePath()
                    + " (set by --glossary-dir or " + GlossarySourceUtils.ENV_GLOSSARY_DIR + ")");
        }
        var merged = Glossary.EMPTY;
        for (var file : glossaryFiles()) {
            merged = merged.overriddenBy(new FileGlossarySource(file).load());
        }
        return merged;
    }

    private List<Path> glossaryFiles() throws IOException {
        // the real path, so a configured directory that is itself a symlink is still walked
        var root = directory.toRealPath();
        try (var paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile)
                    .filter(path -> !isHidden(root.relativize(path)))
                    .filter(path ->
                            GlossaryFormatUtils.isSupported(path.getFileName().toString()))
                    .sorted(Comparator.comparing(
                            path -> root.relativize(path).toString().replace('\\', '/')))
                    .toList();
        }
    }

    private static boolean isHidden(Path relative) {
        for (var segment : relative) {
            if (segment.toString().startsWith(".")) {
                return true;
            }
        }
        return false;
    }
}
