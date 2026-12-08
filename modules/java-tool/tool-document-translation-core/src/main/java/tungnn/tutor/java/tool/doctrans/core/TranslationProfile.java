package tungnn.tutor.java.tool.doctrans.core;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public record TranslationProfile(String name, List<String> instructions) {

    private static final Logger LOGGER = LoggerFactory.getLogger(TranslationProfile.class);
    private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9-]*");

    public TranslationProfile {
        Objects.requireNonNull(name, "name must not be null");
        if (!NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid profile name '" + name + "', expected " + NAME.pattern());
        }
        instructions = instructions == null
                ? List.of()
                : instructions.stream()
                        .filter(Objects::nonNull)
                        .map(String::strip)
                        .filter(part -> !part.isEmpty())
                        .toList();
    }

    public String text() {
        return String.join("\n\n", instructions);
    }

    public static TranslationProfile load(String name, Path instructionsDir, String inlineInstructions) {
        return new TranslationProfile(name, readParts(instructionsDir, inlineInstructions));
    }

    public static String readInstructions(Path instructionsDir, String inlineInstructions) {
        return String.join("\n\n", readParts(instructionsDir, inlineInstructions));
    }

    private static List<String> readParts(Path instructionsDir, String inlineInstructions) {
        var parts = new ArrayList<String>();
        if (instructionsDir != null) {
            parts.addAll(readFiles(instructionsDir));
        }
        if (inlineInstructions != null && !inlineInstructions.isBlank()) {
            parts.add(inlineInstructions.strip());
        }
        return parts;
    }

    private static List<String> readFiles(Path dir) {
        if (!Files.isDirectory(dir)) {
            throw new IllegalArgumentException("Prompt directory not found: " + dir.toAbsolutePath());
        }
        try (var entries = Files.list(dir)) {
            var contents = entries.filter(TranslationProfile::isInstructionFile)
                    .sorted(Comparator.comparing(file -> file.getFileName().toString()))
                    .map(TranslationProfile::read)
                    .filter(content -> !content.isBlank())
                    .toList();
            if (contents.isEmpty()) {
                LOGGER.warn("No .md or .txt instructions found in prompt directory {}", dir.toAbsolutePath());
            }
            return contents;
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read prompt directory " + dir.toAbsolutePath(), e);
        }
    }

    private static boolean isInstructionFile(Path file) {
        var name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return Files.isRegularFile(file) && !name.startsWith(".") && (name.endsWith(".md") || name.endsWith(".txt"));
    }

    private static String read(Path file) {
        try {
            return Files.readString(file).strip();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read prompt file " + file.toAbsolutePath(), e);
        }
    }
}
