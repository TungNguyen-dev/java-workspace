package tungnn.tutor.java.tool.tcmbooktrans.llm;

import tungnn.tutor.java.ai.chat.ConfiguredChat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.ai.chat.ChatReply;
import tungnn.tutor.java.ai.chat.LlmClientChat;
import tungnn.tutor.java.ai.chat.MeteredChat;
import tungnn.tutor.java.ai.chat.MeteredChatException;
import tungnn.tutor.java.ai.chat.MeteringChat;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.ai.chat.cache.CacheMode;
import tungnn.tutor.java.ai.chat.cache.FileChatCache;
import tungnn.tutor.java.ai.config.LlmSpec;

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
        var translate = chats.forStep(Step.TRANSLATE);
        assertThat(chats.forStep(Step.TRANSLATE)).isSameAs(translate);
        assertThat(created).hasValue(1);
        assertThat(chats.forStep(Step.TEXT_CORRECT)).isNotSameAs(translate);
        assertThat(created).hasValue(2);
    }

    @Test
    void shouldKnowIfAStepUsesClaudeWithoutCreatingItsClient() {
        var created = new AtomicInteger();
        var specs = Map.of(Step.TRANSLATE, LlmSpec.parse("claude-cli"), Step.POLISH_TARGET, LlmSpec.parse("deepseek"));
        var fromSpecs = StepChats.of(specs, key -> null);

        assertThat(fromSpecs.usesClaude(Step.TRANSLATE)).isTrue();
        assertThat(fromSpecs.usesClaude(Step.POLISH_TARGET)).isFalse();
        assertThat(fromSpecs.usesClaude(Step.TEXT_CORRECT)).isFalse();

        var fromFactory = StepChats.of(step -> {
            created.incrementAndGet();
            return step == Step.TRANSLATE ? ConfiguredChat.of((system, user) -> user, true) : null;
        });
        assertThat(fromFactory.usesClaude(Step.TRANSLATE)).isTrue();
        assertThat(fromFactory.usesClaude(Step.POLISH_TARGET)).isFalse();
        assertThat(created).hasValue(2);
    }

    @Test
    void shouldBuildAClaudeCliChatFromASpecWithoutStartingAProcess() {
        var chats = StepChats.of(
                Map.of(Step.TRANSLATE, LlmSpec.parse("claude-cli:haiku")),
                Map.of("DOCTRANS_CLAUDE_CLI_CONCURRENCY", "3")::get);

        var chat = chats.forStep(Step.TRANSLATE);

        assertThat(((MeteringChat) chat.chat()).delegate()).isInstanceOf(LlmClientChat.class);
        assertThat(chat.maxConcurrency()).isEqualTo(3);
        assertThatThrownBy(() -> chats.forStep(Step.TEXT_CORRECT)).hasMessageContaining("No LLM configured");
    }

    @Test
    void shouldKeepTheCacheButResetTheUsageForFreshUsage() {
        var calls = new AtomicInteger();
        var cache = new FileChatCache(dir);
        var chats = StepChats.of(step -> new ConfiguredChat(
                        (system, user) -> "answer " + calls.incrementAndGet(), null, false, "fake-model"))
                .withCache(cache, CacheMode.ON);
        chats.forStep(Step.TRANSLATE).chat().chat("system", "user");

        var fresh = chats.withFreshUsage();
        var answer = fresh.forStep(Step.TRANSLATE).chat().chat("system", "user");

        assertThat(answer).isEqualTo("answer 1");
        assertThat(calls).hasValue(1);
        assertThat(fresh.usageTotal()).isNull();
        assertThat(chats.usageTotal()).isNotNull();
    }

    @Test
    void shouldCountUsagePerStepEvenWhenTheFactoryReturnsOneSharedChat() {
        TextChat shared = (system, user) -> "ok";
        var chats = StepChats.of(step -> ConfiguredChat.of(shared));

        chats.forStep(Step.TEXT_CORRECT).chat().chat("s", "u");
        chats.forStep(Step.TRANSLATE).chat().chat("s", "u");
        chats.forStep(Step.TRANSLATE).chat().chat("s", "u");

        assertThat(chats.usageLine(Step.TEXT_CORRECT)).contains("1 calls").contains("tokens not reported by provider");
        assertThat(chats.usageLine(Step.TRANSLATE)).contains("2 calls");
        assertThat(chats.usageLine(Step.POLISH_TARGET)).isNull();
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
        var chat = chats.forStep(Step.POLISH_TARGET).chat();

        chat.chat("s", "u");
        assertThatThrownBy(() -> chat.chat("s", "boom")).isInstanceOf(IllegalStateException.class);

        assertThat(chats.usageLine(Step.POLISH_TARGET))
                .isEqualTo("polish-target (deepseek:deepseek-flash): 2 calls, 1 failed, $n/a, in 1.5k (cache 0),"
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
        var chat = chats.forStep(Step.TRANSLATE).chat();

        assertThatThrownBy(() -> chat.chat("s", "u"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("truncated");

        assertThat(chats.usageLine(Step.TRANSLATE))
                .isEqualTo("translate (claude-cli:sonnet@medium): 1 calls, 1 failed, $0.02, in 900 (cache 0),"
                        + " out 300, thinking 0");
    }
}
