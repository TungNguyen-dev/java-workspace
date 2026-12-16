package tungnn.tutor.java.tool.citationcheck.model;

public record ReferenceEntry(
        String key, String raw, String authors, Integer year, String title, String source, String doi, String url) {

    public ReferenceEntry withKey(String newKey) {
        return new ReferenceEntry(newKey, raw, authors, year, title, source, doi, url);
    }
}
