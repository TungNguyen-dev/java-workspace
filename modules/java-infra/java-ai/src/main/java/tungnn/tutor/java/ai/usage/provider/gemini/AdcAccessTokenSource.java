package tungnn.tutor.java.ai.usage.provider.gemini;

import com.google.auth.oauth2.GoogleCredentials;
import java.io.IOException;
import java.util.List;

final class AdcAccessTokenSource implements AccessTokenSource {

    private static final List<String> SCOPES = List.of("https://www.googleapis.com/auth/cloud-platform");

    private volatile GoogleCredentials credentials;

    @Override
    public String token() throws IOException {
        var current = credentials;
        if (current == null) {
            current = GoogleCredentials.getApplicationDefault().createScoped(SCOPES);
            credentials = current;
        }
        current.refreshIfExpired();
        var token = current.getAccessToken();
        if (token == null) {
            current.refresh();
            token = current.getAccessToken();
        }
        return token.getTokenValue();
    }
}
