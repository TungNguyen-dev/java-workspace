package tungnn.tutor.java.ai.advisor.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.TextChat;

class ChatCacheAdvisorTest {

    @TempDir
    Path dir;

    private final AtomicInteger calls = new AtomicInteger();
    private final TextChat counting = (system, user) -> user + "-" + calls.incrementAndGet();

    private record Cached(ConfiguredChat configured, ChatCacheAdvisor advisor) {
        String chat(String system, String user) {
            return configured.chat().chat(system, user);
        }
    }

    private Cached cached(TextChat answer, CacheMode mode, String namespace, String modelKey) {
        var advisor = new ChatCacheAdvisor(new FileChatCache(dir), mode, namespace, modelKey);
        return new Cached(ConfiguredChat.of(answer).withAdvisors(advisor), advisor);
    }

    private Cached chat(CacheMode mode, String modelKey) {
        return cached(counting, mode, "translate", modelKey);
    }

    @Test
    void shouldReplayTheSavedAnswer() {
        assertThat(chat(CacheMode.ON, "a").chat("s", "u")).isEqualTo("u-1");

        var second = chat(CacheMode.ON, "a");

        assertThat(second.chat("s", "u")).isEqualTo("u-1");
        assertThat(second.advisor().hits()).isEqualTo(1);
        assertThat(second.advisor().misses()).isZero();
        assertThat(calls).hasValue(1);
    }

    @Test
    void shouldMissForAnotherModelOrPrompt() {
        chat(CacheMode.ON, "a").chat("s", "u");

        chat(CacheMode.ON, "b").chat("s", "u");
        chat(CacheMode.ON, "a").chat("other", "u");

        assertThat(calls).hasValue(3);
    }

    @Test
    void shouldSkipReadingOnRefreshButStoreTheNewAnswer() {
        chat(CacheMode.ON, "a").chat("s", "u");

        assertThat(chat(CacheMode.REFRESH, "a").chat("s", "u")).isEqualTo("u-2");
        assertThat(chat(CacheMode.ON, "a").chat("s", "u")).isEqualTo("u-2");
    }

    @Test
    void shouldNeitherReadNorWriteWhenOff() {
        chat(CacheMode.OFF, "a").chat("s", "u");

        assertThat(chat(CacheMode.ON, "a").chat("s", "u")).isEqualTo("u-2");
    }

    @Test
    void shouldForgetAnEvictedAnswer() {
        var chat = chat(CacheMode.ON, "a");
        chat.chat("s", "u");

        chat.configured().evict("s", "u");

        assertThat(chat.chat("s", "u")).isEqualTo("u-2");
    }

    @Test
    void shouldNotStoreABlankAnswer() {
        var blank = cached((s, u) -> "  ", CacheMode.ON, "n", "a");
        blank.chat("s", "u");

        blank.chat("s", "u");

        assertThat(blank.advisor().misses()).isEqualTo(2);
    }

    @Test
    void shouldRejectANamespaceOutsideTheCacheFolder() {
        var cache = new FileChatCache(dir);

        assertThatThrownBy(() -> cache.find("../outside", CacheKeyUtils.sha256("k")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldNotStoreAnAnswerThatCleansToNothing() {
        var thinking = cached((s, u) -> "<think>out of tokens", CacheMode.ON, "n", "a");
        thinking.chat("s", "u");

        thinking.chat("s", "u");

        assertThat(thinking.advisor().misses()).isEqualTo(2);
    }

    @Test
    void shouldNotBringBackTheOldAnswerAfterAFailedRefresh() {
        chat(CacheMode.ON, "a").chat("s", "u");
        var failing = cached(
                (s, u) -> {
                    throw new IllegalStateException("boom");
                },
                CacheMode.REFRESH,
                "translate",
                "a");
        assertThatThrownBy(() -> failing.chat("s", "u")).isInstanceOf(IllegalStateException.class);

        assertThat(chat(CacheMode.ON, "a").chat("s", "u")).isEqualTo("u-2");
    }
}
