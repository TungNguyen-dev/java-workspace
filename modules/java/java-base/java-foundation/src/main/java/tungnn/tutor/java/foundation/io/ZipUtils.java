package tungnn.tutor.java.foundation.io;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class ZipUtils {

    private static final String ZIP_EXTENSION = ".zip";

    private ZipUtils() {}

    public static Path zipDirectory(Path sourceDir) {
        return zipDirectory(sourceDir, Collections.emptyList());
    }

    public static Path zipDirectory(Path sourceDir, List<String> excludeGlobs) {
        Objects.requireNonNull(sourceDir, "sourceDir must not be null");
        if (!Files.isDirectory(sourceDir)) {
            throw new IllegalArgumentException("Not a directory: " + sourceDir);
        }

        // Normalized so that "dir/." does not place the archive inside the directory being zipped
        Path source = sourceDir.toAbsolutePath().normalize();
        Path parent = source.getParent();
        if (parent == null) {
            throw new IllegalArgumentException("Cannot zip a file system root: " + sourceDir);
        }
        // target zip is created as a sibling of sourceDir, same as `zip -r dir.zip dir/`
        Path targetZipFile = parent.resolve(source.getFileName().toString() + ZIP_EXTENSION);

        List<PathMatcher> excludeMatchers = toMatchers(excludeGlobs);

        try {
            writeZip(source.toRealPath(), targetZipFile, excludeMatchers);
        } catch (IOException e) {
            var failure = new UncheckedIOException("Failed to zip directory: " + sourceDir, e);
            try {
                Files.deleteIfExists(targetZipFile);
            } catch (IOException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }

        return targetZipFile;
    }

    private static void writeZip(Path source, Path targetZipFile, List<PathMatcher> excludeMatchers)
            throws IOException {
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(targetZipFile))) {
            Files.walkFileTree(source, new SimpleFileVisitor<>() {

                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    if (dir.equals(source)) {
                        return FileVisitResult.CONTINUE;
                    }
                    Path relativePath = source.relativize(dir);
                    // skip whole subtree to avoid walking files we would exclude anyway
                    return isExcluded(relativePath, excludeMatchers)
                            ? FileVisitResult.SKIP_SUBTREE
                            : FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Path relativePath = source.relativize(file);
                    // Links to directories and broken links have no content to copy
                    boolean unreadableLink = attrs.isSymbolicLink() && !Files.isRegularFile(file);
                    if (!unreadableLink && !isExcluded(relativePath, excludeMatchers)) {
                        zos.putNextEntry(new ZipEntry(toZipEntryName(relativePath)));
                        Files.copy(file, zos);
                        zos.closeEntry();
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
        }
    }

    private static boolean isExcluded(Path relativePath, List<PathMatcher> excludeMatchers) {
        for (PathMatcher matcher : excludeMatchers) {
            if (matcher.matches(relativePath)) {
                return true;
            }
        }
        return false;
    }

    private static List<PathMatcher> toMatchers(List<String> excludeGlobs) {
        if (excludeGlobs == null || excludeGlobs.isEmpty()) {
            return Collections.emptyList();
        }
        FileSystem fileSystem = FileSystems.getDefault();
        List<PathMatcher> matchers = new ArrayList<>(excludeGlobs.size());
        for (String glob : excludeGlobs) {
            matchers.add(fileSystem.getPathMatcher("glob:" + glob));
        }
        return matchers;
    }

    private static String toZipEntryName(Path relativePath) {
        return relativePath.toString().replace(File.separatorChar, '/');
    }
}
