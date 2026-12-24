package tungnn.tutor.java.ai.usage.provider.gemini;

import java.io.IOException;

@FunctionalInterface
public interface AccessTokenSource {

    String token() throws IOException;
}
