package tungnn.tutor.java.ai.advisor.cache;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class CacheKeyUtils {

    private CacheKeyUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static String sha256(String... parts) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
        for (var part : parts) {
            var bytes = (part == null ? "" : part).getBytes(StandardCharsets.UTF_8);
            // The length prefix keeps ("ab", "c") and ("a", "bc") apart
            digest.update((bytes.length + ":").getBytes(StandardCharsets.US_ASCII));
            digest.update(bytes);
        }
        return HexFormat.of().formatHex(digest.digest());
    }
}
