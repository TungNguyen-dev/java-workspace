package tungnn.tutor.java.tool.citation.model;

import java.util.List;

public record CitationOccurrence(List<String> keys, int paragraphIndex, String section, String context) {}
