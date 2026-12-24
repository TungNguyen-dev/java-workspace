package tungnn.tutor.java.foundation.security;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Objects;
import java.util.UUID;
import tungnn.tutor.java.foundation.codec.EncodingUtils;

public final class RandomUtils {

    private static final String ALPHANUMERIC = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private RandomUtils() {}

    public static byte[] randomBytes(int length) {
        requireNonNegative(length);
        var bytes = new byte[length];
        RANDOM.nextBytes(bytes);
        return bytes;
    }

    public static int randomInt(int minInclusive, int maxExclusive) {
        return RANDOM.nextInt(minInclusive, maxExclusive);
    }

    public static String randomAlphanumeric(int length) {
        requireNonNegative(length);
        var result = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            result.append(ALPHANUMERIC.charAt(RANDOM.nextInt(ALPHANUMERIC.length())));
        }
        return result.toString();
    }

    public static String randomToken(int byteLength) {
        return EncodingUtils.base64UrlEncode(randomBytes(byteLength));
    }

    public static String uuid() {
        return UUID.randomUUID().toString();
    }

    public static String uuidWithoutDashes() {
        return uuid().replace("-", "");
    }

    public static String nameUuid(String name) {
        Objects.requireNonNull(name, "name must not be null");
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)).toString();
    }

    private static void requireNonNegative(int length) {
        if (length < 0) {
            throw new IllegalArgumentException("length must not be negative");
        }
    }
}
