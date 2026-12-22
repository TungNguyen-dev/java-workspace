package tungnn.tutor.java.foundation.codec;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;

public final class EncodingUtils {

    private EncodingUtils() {}

    public static String base64Encode(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        return Base64.getEncoder().encodeToString(data);
    }

    public static String base64Encode(String text) {
        return base64Encode(utf8(text));
    }

    public static byte[] base64Decode(String encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        return Base64.getDecoder().decode(encoded);
    }

    public static String base64DecodeToString(String encoded) {
        return new String(base64Decode(encoded), StandardCharsets.UTF_8);
    }

    public static String base64UrlEncode(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        return Base64.getUrlEncoder().withoutPadding().encodeToString(data);
    }

    public static String base64UrlEncode(String text) {
        return base64UrlEncode(utf8(text));
    }

    public static byte[] base64UrlDecode(String encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        return Base64.getUrlDecoder().decode(encoded);
    }

    public static String base64UrlDecodeToString(String encoded) {
        return new String(base64UrlDecode(encoded), StandardCharsets.UTF_8);
    }

    public static String hexEncode(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        return HexFormat.of().formatHex(data);
    }

    public static byte[] hexDecode(String hex) {
        Objects.requireNonNull(hex, "hex must not be null");
        return HexFormat.of().parseHex(hex);
    }

    public static String urlEncode(String text) {
        Objects.requireNonNull(text, "text must not be null");
        // Form encoding: a space becomes '+', suitable for query strings and form bodies but not path segments
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    public static String urlDecode(String text) {
        Objects.requireNonNull(text, "text must not be null");
        return URLDecoder.decode(text, StandardCharsets.UTF_8);
    }

    private static byte[] utf8(String text) {
        Objects.requireNonNull(text, "text must not be null");
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
