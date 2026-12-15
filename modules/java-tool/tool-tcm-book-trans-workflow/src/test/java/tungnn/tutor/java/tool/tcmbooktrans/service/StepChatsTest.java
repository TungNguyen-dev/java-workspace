package tungnn.tutor.java.tool.tcmbooktrans.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.ai.chat.ChatReply;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.LlmClientChat;
import tungnn.tutor.java.ai.chat.MeteredChat;
import tungnn.tutor.java.ai.chat.MeteredChatException;
import tungnn.tutor.java.ai.chat.MeteringChat;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.ai.chat.cache.CacheMode;
import tungnn.tutor.java.ai.chat.cache.ChatCache;
import tungnn.tutor.java.ai.chat.cache.FileChatCache;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;

class StepChatsTest {

    @TempDir
    Path dir;

    @Test
    void shouldCreateEachStepChatLazilyAndOnce() {
        var created = new AtomicInteger();
        var chats = StepChats.of(step -> {
            created.incrementAndGet();
            return ConfiguredChat.of((system, user) -> step.name());
        });

        assertThat(created).hasValue(0);
        var translate = chats.forStep(Step.TRANSLATE_SEGMENTS);
        assertThat(chats.forStep(Step.TRANSLATE_SEGMENTS)).isSameAs(translate);
        assertThat(created).hasValue(1);
        assertThat(chats.forStep(Step.CLEAN_MARKDOWN)).isNotSameAs(translate);
        assertThat(created).hasValue(2);
    }

    @Test
    void shouldKnowIfAStepUsesClaudeWithoutCreatingItsClient() {
        var created = new AtomicInteger();
        var specs = Map.of(
                Step.TRANSLATE_SEGMENTS,
                LlmSpec.parse("claude-cli"),
                Step.REFINE_TRANSLATION,
                LlmSpec.parse("deepseek"));
        var fromSpecs = StepChats.of(specs, key -> null);

        assertThat(fromSpecs.usesClaude(Step.TRANSLATE_SEGMENTS)).isTrue();
        assertThat(fromSpecs.usesClaude(Step.REFINE_TRANSLATION)).isFalse();
        assertThat(fromSpecs.usesClaude(Step.CLEAN_MARKDOWN)).isFalse();

        var fromFactory = StepChats.of(step -> {
            created.incrementAndGet();
            return step == Step.TRANSLATE_SEGMENTS ? ConfiguredChat.of((system, user) -> user, true) : null;
        });
        assertThat(fromFactory.usesClaude(Step.TRANSLATE_SEGMENTS)).isTrue();
        assertThat(fromFactory.usesClaude(Step.REFINE_TRANSLATION)).isFalse();
        assertThat(created).hasValue(2);
    }

    @Test
    void shouldBuildAClaudeCliChatFromASpecWithoutStartingAProcess() {
        var chats = StepChats.of(
                Map.of(Step.TRANSLATE_SEGMENTS, LlmSpec.parse("claude-cli:haiku")),
                Map.of("DOCTRANS_CLAUDE_CLI_CONCURRENCY", "3")::get);

        var chat = chats.forStep(Step.TRANSLATE_SEGMENTS);

        assertThat(((MeteringChat) chat.chat()).delegate()).isInstanceOf(LlmClientChat.class);
        assertThat(chat.maxConcurrency()).isEqualTo(3);
        assertThatThrownBy(() -> chats.forStep(Step.CLEAN_MARKDOWN)).hasMessageContaining("No LLM configured");
    }

    @Test
    void shouldKeepTheCacheButResetTheUsageForFreshUsage() {
        var calls = new AtomicInteger();
        var cache = new FileChatCache(dir);
        var chats = StepChats.of(step -> new ConfiguredChat(
                        (system, user) -> "answer " + calls.incrementAndGet(), null, false, "fake-model"))
                .withCache(cache, CacheMode.ON);
        chats.forStep(Step.TRANSLATE_SEGMENTS).chat().chat("system", "user");

        var fresh = chats.withFreshUsage();
        var answer = fresh.forStep(Step.TRANSLATE_SEGMENTS).chat().chat("system", "user");

        assertThat(answer).isEqualTo("answer 1");
        assertThat(calls).hasValue(1);
        assertThat(fresh.usageTotal()).isNull();
        assertThat(chats.usageTotal()).isNotNull();
    }

    @Test
    void shouldCacheLlmAnswersUnderTheStepNamesFromBeforeTheRename() {
        var namespaces = new ArrayList<String>();
        ChatCache recording = new ChatCache() {
            @Override
            public Optional<String> find(String namespace, String key) {
                namespaces.add(namespace);
                return Optional.empty();
            }

            @Override
            public void save(String namespace, String key, String answer) {}

            @Override
            public void evict(String namespace, String key) {}
        };
        var chats = StepChats.of(step -> new ConfiguredChat((system, user) -> "answer", null, false, "fake-model"))
                .withCache(recording, CacheMode.ON);

        chats.forStep(Step.CLEAN_MARKDOWN).chat().chat("system", "user");
        chats.forStep(Step.TRANSLATE_SEGMENTS).chat().chat("system", "user");
        chats.forStep(Step.REFINE_TRANSLATION).chat().chat("system", "user");
        chats.forStep(Step.FORMAT_TRANSLATION).chat().chat("system", "user");

        assertThat(namespaces).containsExactly("text-correct", "translate", "polish-target", "format-target");
    }

    @Test
    void shouldCountUsagePerStepEvenWhenTheFactoryReturnsOneSharedChat() {
        TextChat shared = (system, user) -> "ok";
        var chats = StepChats.of(step -> ConfiguredChat.of(shared));

        chats.forStep(Step.CLEAN_MARKDOWN).chat().chat("s", "u");
        chats.forStep(Step.TRANSLATE_SEGMENTS).chat().chat("s", "u");
        chats.forStep(Step.TRANSLATE_SEGMENTS).chat().chat("s", "u");

        assertThat(chats.usageLine(Step.CLEAN_MARKDOWN))
                .contains("1 calls")
                .contains("tokens not reported by provider");
        assertThat(chats.usageLine(Step.TRANSLATE_SEGMENTS)).contains("2 calls");
        assertThat(chats.usageLine(Step.REFINE_TRANSLATION)).isNull();
        assertThat(chats.usageTotal()).contains("3 calls");
    }

    @Test
    void shouldRecordTokensOfAMeteredChatAndFailures() {
        class Metered implements TextChat, MeteredChat {
            @Override
            public String chat(String system, String user) {
                return chatWithUsage(system, user).text();
            }

            @Override
            public ChatReply chatWithUsage(String system, String user) {
                if ("boom".equals(user)) {
                    throw new IllegalStateException("boom");
                }
                return new ChatReply("ok", 1500L, 0L, 500L, null, null);
            }
        }
        var chats = StepChats.of(step -> new ConfiguredChat(new Metered(), null, false, "deepseek:deepseek-flash"));
        var chat = chats.forStep(Step.REFINE_TRANSLATION).chat();

        chat.chat("s", "u");
        assertThatThrownBy(() -> chat.chat("s", "boom")).isInstanceOf(IllegalStateException.class);

        assertThat(chats.usageLine(Step.REFINE_TRANSLATION))
                .isEqualTo("refine-translation (deepseek:deepseek-flash): 2 calls, 1 failed, $n/a, in 1.5k (cache 0),"
                        + " out 500, thinking 0");
    }

    @Test
    void shouldKeepTheTokensOfAFailedMeteredCall() {
        class Failing implements TextChat, MeteredChat {
            @Override
            public String chat(String system, String user) {
                return chatWithUsage(system, user).text();
            }

            @Override
            public ChatReply chatWithUsage(String system, String user) {
                throw new MeteredChatException(
                        new IllegalStateException("truncated"), new ChatReply(null, 900L, 0L, 300L, 0L, 0.02));
            }
        }
        var chats = StepChats.of(step -> new ConfiguredChat(new Failing(), null, false, "claude-cli:sonnet@medium"));
        var chat = chats.forStep(Step.TRANSLATE_SEGMENTS).chat();

        assertThatThrownBy(() -> chat.chat("s", "u"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("truncated");

        assertThat(chats.usageLine(Step.TRANSLATE_SEGMENTS))
                .isEqualTo("translate-segments (claude-cli:sonnet@medium): 1 calls, 1 failed, $0.02, in 900 (cache 0),"
                        + " out 300, thinking 0");
    }
}
