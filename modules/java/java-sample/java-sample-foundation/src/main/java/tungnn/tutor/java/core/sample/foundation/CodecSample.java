package tungnn.tutor.java.core.sample.foundation;

import java.nio.charset.StandardCharsets;
import tungnn.tutor.java.foundation.codec.EncodingUtils;
import tungnn.tutor.java.foundation.security.HashUtils;

public class CodecSample {

    static void main(String[] args) {
        String text = "hello world?>";

        String base64 = EncodingUtils.base64Encode(text);
        System.out.println("Base64: " + base64 + " -> " + EncodingUtils.base64DecodeToString(base64));
        System.out.println("Base64 URL: " + EncodingUtils.base64UrlEncode(text));
        System.out.println("Hex: " + EncodingUtils.hexEncode(text.getBytes(StandardCharsets.UTF_8)));
        System.out.println("URL: " + EncodingUtils.urlEncode(text));

        System.out.println("SHA-256: " + HashUtils.sha256(text));
        // A demo key only: load real keys from the environment or a secret store
        String signature = HashUtils.hmacSha256("demo-key", text);
        System.out.println("HMAC-SHA256: " + signature);
        // Comparing signatures in constant time does not leak how many characters matched
        System.out.println(
                "Signature valid: " + HashUtils.constantTimeEquals(signature, HashUtils.hmacSha256("demo-key", text)));
    }
}
