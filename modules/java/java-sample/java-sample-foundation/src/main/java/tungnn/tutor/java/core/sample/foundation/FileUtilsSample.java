package tungnn.tutor.java.core.sample.foundation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import tungnn.tutor.java.foundation.io.FileUtils;

public class FileUtilsSample {

    static void main(String[] args) throws IOException {
        Path root = Files.createTempDirectory("file-utils-sample");
        try {
            Path notes = root.resolve("source/docs/notes.txt");
            // Missing parent directories are created
            FileUtils.writeString(notes, "first line\n");
            FileUtils.appendString(notes, "second line\n");
            System.out.print(FileUtils.readString(notes));
            System.out.println("Size: " + FileUtils.size(notes) + " bytes");

            Path copy = root.resolve("copy");
            FileUtils.copyDirectory(root.resolve("source"), copy);
            System.out.println("Text files in the copy: "
                    + FileUtils.findByExtension(copy, "txt").stream()
                            .map(root::relativize)
                            .toList());
        } finally {
            FileUtils.deleteRecursively(root);
        }
        System.out.println("Temp directory deleted: " + !FileUtils.exists(root));
    }
}
