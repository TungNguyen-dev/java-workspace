package tungnn.tutor.java.tool.pricecompare.utils;

import java.net.URI;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

public final class UrlUtils {

    private UrlUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static String canonical(String url) {
        try {
            var uri = URI.create(url.strip());
            var query = uri.getRawQuery();
            if (query != null) {
                query = Arrays.stream(query.split("&"))
                        .filter(pair ->
                                !pair.startsWith("utm_") && !pair.startsWith("spid=") && !pair.startsWith("src="))
                        .collect(Collectors.joining("&"));
            }
            var host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            var path = uri.getRawPath() == null ? "" : uri.getRawPath().replaceAll("/+$", "");
            return uri.getScheme() + "://" + host + path + (query == null || query.isEmpty() ? "" : "?" + query);
        } catch (IllegalArgumentException e) {
            return url.strip();
        }
    }

    public static String hostName(String url) {
        try {
            var host = URI.create(url.strip()).getHost();
            if (host == null) {
                return "web";
            }
            return host.toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
        } catch (IllegalArgumentException e) {
            return "web";
        }
    }
}
