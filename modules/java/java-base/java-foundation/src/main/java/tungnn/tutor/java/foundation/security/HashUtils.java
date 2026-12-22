package tungnn.tutor.java.foundation.security;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class HashUtils {

    private static final String MD5 = "MD5";
    private static final String SHA_1 = "SHA-1";
    private static final String SHA_256 = "SHA-256";
    private static final String SHA_512 = "SHA-512";
    private static final String HMAC_SHA_256 = "HmacSHA256";

    private HashUtils() {}

    public static String md5(String text) {
        return hex(MD5, utf8(text));
    }

    public static String md5(byte[] data) {
        return hex(MD5, data);
    }

    public static String md5(Path path) {
        return hex(MD5, path);
    }

    public static String sha1(String text) {
        return hex(SHA_1, utf8(text));
    }

    public static String sha1(byte[] data) {
        return hex(SHA_1, data);
    }

    public static String sha1(Path path) {
        return hex(SHA_1, path);
    }

    public static String sha256(String text) {
        return hex(SHA_256, utf8(text));
    }

    public static String sha256(byte[] data) {
        return hex(SHA_256, data);
    }

    public static String sha256(Path path) {
        return hex(SHA_256, path);
    }

    public static String sha512(String text) {
        return hex(SHA_512, utf8(text));
    }

    public static String sha512(byte[] data) {
        return hex(SHA_512, data);
    }

    public static String sha512(Path path) {
        return hex(SHA_512, path);
    }

    public static byte[] digest(String algorithm, byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        return messageDigest(algorithm).digest(data);
    }

    public static String hmacSha256(byte[] key, byte[] data) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(data, "data must not be null");
        try {
            var mac = Mac.getInstance(HMAC_SHA_256);
            mac.init(new SecretKeySpec(key, HMAC_SHA_256));
            return HexFormat.of().formatHex(mac.doFinal(data));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HMAC computation failed: " + e.getMessage(), e);
        }
    }

    public static String hmacSha256(String key, String data) {
        return hmacSha256(utf8(key), utf8(data));
    }

    public static boolean constantTimeEquals(String first, String second) {
        return MessageDigest.isEqual(utf8(first), utf8(second));
    }

    private static String hex(String algorithm, byte[] data) {
        // MD5 and SHA-1 are broken for security purposes, use them only for checksums and legacy interop
        return HexFormat.of().formatHex(digest(algorithm, data));
    }

    private static String hex(String algorithm, Path path) {
        Objects.requireNonNull(path, "path must not be null");
        var digest = messageDigest(algorithm);
        try (var in = new DigestInputStream(Files.newInputStream(path), digest)) {
            in.transferTo(OutputStream.nullOutputStream());
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to hash file: " + path, e);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static MessageDigest messageDigest(String algorithm) {
        try {
            return MessageDigest.getInstance(algorithm);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Unsupported algorithm: " + algorithm, e);
        }
    }

    private static byte[] utf8(String text) {
        Objects.requireNonNull(text, "text must not be null");
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
