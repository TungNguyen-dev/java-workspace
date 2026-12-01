package tungnn.tutor.java.ai.chat.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.ai.chat.TextChat;

class CachingTextChatTest {

    @TempDir
    Path dir;

    private final AtomicInteger calls = new AtomicInteger();
    private final TextChat counting = (system, user) -> user + "-" + calls.incrementAndGet();

    private CachingTextChat chat(CacheMode mode, String modelKey) {
        return new CachingTextChat(counting, new FileChatCache(dir), mode, "translate", modelKey);
    }

    @Test
    void shouldReplayTheSavedAnswer() {
        assertThat(chat(CacheMode.ON, "a").chat("s", "u")).isEqualTo("u-1");

        var second = chat(CacheMode.ON, "a");

        assertThat(second.chat("s", "u")).isEqualTo("u-1");
        assertThat(second.hits()).isEqualTo(1);
        assertThat(second.misses()).isZero();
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

        chat.evict("s", "u");

        assertThat(chat.chat("s", "u")).isEqualTo("u-2");
    }

    @Test
    void shouldNotStoreABlankAnswer() {
        var blank = new CachingTextChat((s, u) -> "  ", new FileChatCache(dir), CacheMode.ON, "n", "a");
        blank.chat("s", "u");

        blank.chat("s", "u");

        assertThat(blank.misses()).isEqualTo(2);
    }

    @Test
    void shouldRejectANamespaceOutsideTheCacheFolder() {
        var cache = new FileChatCache(dir);

        assertThatThrownBy(() -> cache.find("../outside", CacheKeyUtils.sha256("k")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldNotStoreAnAnswerThatCleansToNothing() {
        var thinking = new CachingTextChat(
                (s, u) -> "<think>out of tokens", new FileChatCache(dir), CacheMode.ON, "n", "a");
        thinking.chat("s", "u");

        thinking.chat("s", "u");

        assertThat(thinking.misses()).isEqualTo(2);
    }

    @Test
    void shouldNotBringBackTheOldAnswerAfterAFailedRefresh() {
        chat(CacheMode.ON, "a").chat("s", "u");
        var failing = new CachingTextChat(
                (s, u) -> {
                    throw new IllegalStateException("boom");
                },
                new FileChatCache(dir),
                CacheMode.REFRESH,
                "translate",
                "a");
        assertThatThrownBy(() -> failing.chat("s", "u")).isInstanceOf(IllegalStateException.class);

        assertThat(chat(CacheMode.ON, "a").chat("s", "u")).isEqualTo("u-2");
    }
}
