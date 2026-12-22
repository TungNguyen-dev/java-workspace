package tungnn.tutor.java.tool.citationcheck.verify;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class JdkHttpFetcher implements HttpFetcher {

    public static final String MAILTO_ENV = "CROSSREF_MAILTO";

    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(TIMEOUT)
            .build();
    private final String userAgent;

    public JdkHttpFetcher(String mailto) {
        this.userAgent =
                "citation-check/1.0" + (mailto == null || mailto.isBlank() ? "" : " (mailto:" + mailto.strip() + ")");
    }

    public static JdkHttpFetcher fromEnv() {
        return new JdkHttpFetcher(System.getenv(MAILTO_ENV));
    }

    @Override
    public HttpResult get(String url) throws IOException {
        try {
            var request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(TIMEOUT)
                    .header("User-Agent", userAgent)
                    .header("Accept", "application/json,text/html;q=0.9,*/*;q=0.5")
                    .GET()
                    .build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return new HttpResult(
                    response.statusCode(),
                    response.body(),
                    response.uri().toString(),
                    response.headers().firstValue("Content-Type").orElse(null));
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid URL: " + url, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while fetching " + url, e);
        }
    }
}
