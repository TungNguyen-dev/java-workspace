package tungnn.tutor.java.core.lib.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HashUtilsTest {

    private static final String SHA_256_ABC = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    @Test
    void matchesKnownVectors() {
        assertThat(HashUtils.md5("abc")).isEqualTo("900150983cd24fb0d6963f7d28e17f72");
        assertThat(HashUtils.sha1("abc")).isEqualTo("a9993e364706816aba3e25717850c26c9cd0d89d");
        assertThat(HashUtils.sha256("abc")).isEqualTo(SHA_256_ABC);
        assertThat(HashUtils.sha512("abc"))
                .isEqualTo("ddaf35a193617abacc417349ae20413112e6fa4e89a97ea20a9eeee64b55d39a"
                        + "2192992a274fc1a836ba3c23a3feebbd454d4423643ce80e2a9ac94fa54ca49f");
        assertThat(HashUtils.hmacSha256("Jefe", "what do ya want for nothing?"))
                .isEqualTo("5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843");
    }

    @Test
    void hashesFiles(@TempDir Path dir) throws IOException {
        var file = Files.writeString(dir.resolve("a.txt"), "abc");

        assertThat(HashUtils.sha256(file)).isEqualTo(SHA_256_ABC);
        assertThatThrownBy(() -> HashUtils.sha256(dir.resolve("missing")))
                .isInstanceOf(UncheckedIOException.class);
    }

    @Test
    void comparesAndRejectsUnknownAlgorithms() {
        assertThat(HashUtils.constantTimeEquals("a", "a")).isTrue();
        assertThat(HashUtils.constantTimeEquals("a", "b")).isFalse();
        assertThatThrownBy(() -> HashUtils.digest("nope", new byte[0])).isInstanceOf(IllegalStateException.class);
    }
}
