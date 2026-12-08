package tungnn.tutor.java.tool.hub.plugin.tcmbooktrans;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

final class RunArchiveUtils {

    private RunArchiveUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    static byte[] zip(Path runDir) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes);
                var walk = Files.walk(runDir)) {
            List<Path> files = walk.filter(Files::isRegularFile).sorted().toList();
            for (Path file : files) {
                add(zip, entryName(runDir, file), file);
            }
        }
        return bytes.toByteArray();
    }

    static byte[] zip(Map<String, Path> entries) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            for (var entry : entries.entrySet()) {
                var path = entry.getValue();
                if (!Files.isDirectory(path)) {
                    add(zip, entry.getKey(), path);
                    continue;
                }
                try (var walk = Files.walk(path)) {
                    for (Path file : walk.filter(Files::isRegularFile).sorted().toList()) {
                        add(zip, entry.getKey() + "/" + entryName(path, file), file);
                    }
                }
            }
        }
        return bytes.toByteArray();
    }

    private static String entryName(Path root, Path file) {
        return root.relativize(file).toString().replace('\\', '/');
    }

    private static void add(ZipOutputStream zip, String name, Path file) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        Files.copy(file, zip);
        zip.closeEntry();
    }
}
