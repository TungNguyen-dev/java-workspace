package tungnn.tutor.java.foundation.io.stream;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class IoStreamUtilsTest {

    @Test
    void readsAndCopiesStreams() {
        var out = new ByteArrayOutputStream();

        assertThat(IoStreamUtils.copy(IoStreamUtils.toInputStream("abc"), out)).isEqualTo(3);
        assertThat(out.toString(StandardCharsets.UTF_8)).isEqualTo("abc");
        assertThat(IoStreamUtils.readAllBytes(IoStreamUtils.toInputStream("a"))).containsExactly('a');
        assertThat(IoStreamUtils.toString(IoStreamUtils.toInputStream("Huế"), StandardCharsets.UTF_8))
                .isEqualTo("Huế");
        assertThat(IoStreamUtils.readLines(IoStreamUtils.toInputStream("a\r\nb\n")))
                .containsExactly("a", "b");
    }

    @Test
    void closesEverythingQuietly() {
        var closed = new AtomicInteger();
        AutoCloseable failing = () -> {
            throw new IllegalStateException("boom");
        };

        IoStreamUtils.closeQuietly(failing, null, closed::incrementAndGet);

        assertThat(closed).hasValue(1);
    }
}
