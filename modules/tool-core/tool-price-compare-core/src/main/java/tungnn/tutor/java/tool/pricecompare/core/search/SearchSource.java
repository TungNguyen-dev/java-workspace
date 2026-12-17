package tungnn.tutor.java.tool.pricecompare.core.search;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;

public record SearchSource(String name, String searchUrlTemplate, String hostFragment, boolean antiBot) {

    public static final String QUERY_PLACEHOLDER = "{q}";

    public SearchSource {
        Objects.requireNonNull(name, "name must not be null");
        hostFragment = hostFragment == null ? null : hostFragment.strip().toLowerCase(Locale.ROOT);
        Objects.requireNonNull(searchUrlTemplate, "searchUrlTemplate must not be null");
        if (!searchUrlTemplate.contains(QUERY_PLACEHOLDER)) {
            throw new IllegalArgumentException("searchUrlTemplate must contain " + QUERY_PLACEHOLDER + ": " + name);
        }
    }

    public String searchUrl(String text) {
        return searchUrlTemplate.replace(QUERY_PLACEHOLDER, URLEncoder.encode(text, StandardCharsets.UTF_8));
    }

    public boolean isGeneric() {
        return hostFragment == null || hostFragment.isBlank();
    }

    public boolean matches(String name) {
        return this.name.equalsIgnoreCase(name == null ? "" : name.strip().toLowerCase(Locale.ROOT));
    }
}
