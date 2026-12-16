package tungnn.tutor.java.tool.citationcheck.verify;

import java.io.IOException;

public interface HttpFetcher {

    HttpResult get(String url) throws IOException;

    record HttpResult(int status, String body, String finalUrl, String contentType) {

        public HttpResult(int status, String body, String finalUrl) {
            this(status, body, finalUrl, null);
        }
    }
}
