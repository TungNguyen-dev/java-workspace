package tungnn.tutor.java.tool.doctrans.tcm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.ai.chat.model.ChatReply;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.LlmClientChat;
import tungnn.tutor.java.ai.chat.MeteredChat;
import tungnn.tutor.java.ai.chat.model.MeteredChatException;
import tungnn.tutor.java.ai.chat.MeteringChat;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.ai.chat.cache.CacheMode;
import tungnn.tutor.java.ai.chat.cache.ChatCache;
import tungnn.tutor.java.ai.chat.cache.FileChatCache;
import tungnn.tutor.java.ai.config.LlmModel;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;

class StepChatsTest {

  @TempDir Path dir;

  @Test
  void shouldCreateEachStepChatLazilyAndOnce() {
    var created = new AtomicInteger();
    var chats =
        StepChats.of(
            step -> {
              created.incrementAndGet();
              return ConfiguredChat.of((system, user) -> step.name());
            });

    assertThat(created).hasValue(0);
    var translate = chats.forStep(StepId.TRANSLATE);
    assertThat(chats.forStep(StepId.TRANSLATE)).isSameAs(translate);
    assertThat(created).hasValue(1);
    assertThat(chats.forStep(StepId.CORRECT_TEXT)).isNotSameAs(translate);
    assertThat(created).hasValue(2);
  }

  @Test
  void shouldKnowIfAStepUsesClaudeWithoutCreatingItsClient() {
    var created = new AtomicInteger();
    var specs =
        Map.of(
            StepId.TRANSLATE,
            new LlmSettings(LlmProvider.CLAUDE_CHAT, LlmModel.CLAUDE_SONNET_5_5),
            StepId.REFINE_TRANSLATION,
            new LlmSettings(LlmProvider.DEEPSEEK, LlmModel.DEEPSEEK_V4_FLASH));
    var fromSpecs = StepChats.of(specs, key -> null);

    assertThat(fromSpecs.usesClaude(StepId.TRANSLATE)).isTrue();
    assertThat(fromSpecs.usesClaude(StepId.REFINE_TRANSLATION)).isFalse();
    assertThat(fromSpecs.usesClaude(StepId.CORRECT_TEXT)).isFalse();

    var fromFactory =
        StepChats.of(
            step -> {
              created.incrementAndGet();
              return step == StepId.TRANSLATE
                  ? ConfiguredChat.of((system, user) -> user, true)
                  : null;
            });
    assertThat(fromFactory.usesClaude(StepId.TRANSLATE)).isTrue();
    assertThat(fromFactory.usesClaude(StepId.REFINE_TRANSLATION)).isFalse();
    assertThat(created).hasValue(2);
  }

  @Test
  void shouldBuildAClaudeCliChatFromASpecWithoutStartingAProcess() {
    var chats =
        StepChats.of(
            Map.of(
                StepId.TRANSLATE,
                new LlmSettings(LlmProvider.CLAUDE_CHAT, LlmModel.CLAUDE_HAIKU_5_5)),
            Map.of("CLAUDE_CLI_CONCURRENCY", "3")::get);

    var chat = chats.forStep(StepId.TRANSLATE);

    assertThat(((MeteringChat) chat.chat()).delegate()).isInstanceOf(LlmClientChat.class);
    assertThat(chat.maxConcurrency()).isEqualTo(3);
    assertThatThrownBy(() -> chats.forStep(StepId.CORRECT_TEXT))
        .hasMessageContaining("No LLM configured");
  }

  @Test
  void shouldKeepTheCacheButResetTheUsageForFreshUsage() {
    var calls = new AtomicInteger();
    var cache = new FileChatCache(dir);
    var chats =
        StepChats.of(
                step ->
                    new ConfiguredChat(
                        (system, user) -> "answer " + calls.incrementAndGet(),
                        null,
                        false,
                        "fake-model"))
            .withCache(cache, CacheMode.ON);
    chats.forStep(StepId.TRANSLATE).chat().chat("system", "user");

    var fresh = chats.withFreshUsage();
    var answer = fresh.forStep(StepId.TRANSLATE).chat().chat("system", "user");

    assertThat(answer).isEqualTo("answer 1");
    assertThat(calls).hasValue(1);
    assertThat(fresh.usageTotal()).isNull();
    assertThat(chats.usageTotal()).isNotNull();
  }

  @Test
  void shouldCacheLlmAnswersUnderTheStepNamesFromBeforeTheRename() {
    var namespaces = new ArrayList<String>();
    ChatCache recording =
        new ChatCache() {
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
    var chats =
        StepChats.of(
                step -> new ConfiguredChat((system, user) -> "answer", null, false, "fake-model"))
            .withCache(recording, CacheMode.ON);

    chats.forStep(StepId.CORRECT_TEXT).chat().chat("system", "user");
    chats.forStep(StepId.TRANSLATE).chat().chat("system", "user");
    chats.forStep(StepId.REFINE_TRANSLATION).chat().chat("system", "user");
    chats.forStep(StepId.FORMAT_FORMULAS).chat().chat("system", "user");

    assertThat(namespaces)
        .containsExactly("text-correct", "translate", "polish-target", "format-target");
  }

  @Test
  void shouldCountUsagePerStepEvenWhenTheFactoryReturnsOneSharedChat() {
    TextChat shared = (system, user) -> "ok";
    var chats = StepChats.of(step -> ConfiguredChat.of(shared));

    chats.forStep(StepId.CORRECT_TEXT).chat().chat("s", "u");
    chats.forStep(StepId.TRANSLATE).chat().chat("s", "u");
    chats.forStep(StepId.TRANSLATE).chat().chat("s", "u");

    assertThat(chats.usageLine(StepId.CORRECT_TEXT))
        .contains("1 calls")
        .contains("tokens not reported by provider");
    assertThat(chats.usageLine(StepId.TRANSLATE)).contains("2 calls");
    assertThat(chats.usageLine(StepId.REFINE_TRANSLATION)).isNull();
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
    var chats =
        StepChats.of(
            step -> new ConfiguredChat(new Metered(), null, false, "deepseek:deepseek-v4-flash"));
    var chat = chats.forStep(StepId.REFINE_TRANSLATION).chat();

    chat.chat("s", "u");
    assertThatThrownBy(() -> chat.chat("s", "boom")).isInstanceOf(IllegalStateException.class);

    assertThat(chats.usageLine(StepId.REFINE_TRANSLATION))
        .isEqualTo(
            "refine-translation (deepseek:deepseek-v4-flash): 2 calls, 1 failed, $n/a, in 1.5k (cache 0),"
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
    var chats =
        StepChats.of(
            step -> new ConfiguredChat(new Failing(), null, false, "claude-chat:sonnet@medium"));
    var chat = chats.forStep(StepId.TRANSLATE).chat();

    assertThatThrownBy(() -> chat.chat("s", "u"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("truncated");

    assertThat(chats.usageLine(StepId.TRANSLATE))
        .isEqualTo(
            "translate (claude-chat:sonnet@medium): 1 calls, 1 failed, $0.02, in 900 (cache 0),"
                + " out 300, thinking 0");
  }
}
