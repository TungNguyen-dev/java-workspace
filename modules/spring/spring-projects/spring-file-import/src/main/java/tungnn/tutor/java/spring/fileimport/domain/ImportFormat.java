package tungnn.tutor.java.spring.fileimport.domain;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum ImportFormat {
    CSV,
    XLSX,
    JSON;

    public static Optional<ImportFormat> fromFileName(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(format -> lower.endsWith("." + format.name().toLowerCase(Locale.ROOT)))
                .findFirst();
    }
}
