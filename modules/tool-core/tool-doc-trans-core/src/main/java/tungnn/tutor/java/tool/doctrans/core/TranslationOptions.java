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

public record TranslationOptions(String profile, List<String> instructions) {

    private static final Logger LOGGER = LoggerFactory.getLogger(TranslationOptions.class);
    private static final Pattern PROFILE_NAME = Pattern.compile("[a-z0-9][a-z0-9-]*");

    public static final TranslationOptions NONE = new TranslationOptions(null, List.of());

    public TranslationOptions {
        if (profile != null && !PROFILE_NAME.matcher(profile).matches()) {
            throw new IllegalArgumentException(
                    "Invalid profile name '" + profile + "', expected " + PROFILE_NAME.pattern());
        }
        instructions = instructions == null
                ? List.of()
                : instructions.stream()
                        .filter(Objects::nonNull)
                        .map(String::strip)
                        .filter(part -> !part.isEmpty())
                        .toList();
    }

    public static TranslationOptions of(List<String> instructions) {
        return new TranslationOptions(null, instructions);
    }

    public static TranslationOptions load(String profile, Path instructionsDir, String inlineInstructions) {
        return new TranslationOptions(profile, readParts(instructionsDir, inlineInstructions));
    }

    public static String readInstructions(Path instructionsDir, String inlineInstructions) {
        return String.join("\n\n", readParts(instructionsDir, inlineInstructions));
    }

    public String text() {
        return String.join("\n\n", instructions);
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
            var contents = entries.filter(TranslationOptions::isInstructionFile)
                    .sorted(Comparator.comparing(file -> file.getFileName().toString()))
                    .map(TranslationOptions::read)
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
