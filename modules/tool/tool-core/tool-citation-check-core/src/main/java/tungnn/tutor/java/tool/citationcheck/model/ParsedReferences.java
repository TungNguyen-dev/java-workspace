package tungnn.tutor.java.tool.citationcheck.model;

import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

public record ParsedReferences(int start, String section, List<ReferenceEntry> entries) {

    public static final ParsedReferences NONE = new ParsedReferences(Integer.MAX_VALUE, "", List.of());

    public boolean covers(DocParagraph paragraph) {
        return paragraph.index() >= start && Objects.equals(paragraph.section(), section);
    }

    public boolean numbered() {
        return !entries.isEmpty()
                && entries.stream().allMatch(entry -> entry.key().matches("\\d+"));
    }

    public ParsedReferences withSequentialNumbers() {
        var renumbered = IntStream.range(0, entries.size())
                .mapToObj(i -> entries.get(i).withKey(String.valueOf(i + 1)))
                .toList();
        return new ParsedReferences(start, section, renumbered);
    }
}
