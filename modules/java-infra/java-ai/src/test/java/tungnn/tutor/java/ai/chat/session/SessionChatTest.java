package tungnn.tutor.java.ai.chat.session;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import tungnn.tutor.java.ai.advisor.usage.ChatUsageUtils;
import tungnn.tutor.java.ai.client.LlmClient;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.provider.LlmProvider;

class SessionChatTest {

    private final List<Prompt> prompts = new ArrayList<>();

    private LlmClient client() {
        ChatModel model = prompt -> {
            prompts.add(prompt);
            return new ChatResponse(
                    List.of(new Generation(new AssistantMessage("reply-" + prompts.size()))),
                    ChatResponseMetadata.builder()
                            .usage(new DefaultUsage(120, 30))
                            .build());
        };
        return LlmClientUtils.of(model, LlmProvider.ANTHROPIC);
    }

    private static List<String> texts(Prompt prompt, MessageType type) {
        return prompt.getInstructions().stream()
                .filter(message -> message.getMessageType() == type)
                .map(Message::getText)
                .toList();
    }

    @Test
    void shouldSendTheEarlierTurnsWithTheNextOne() {
        var chat = SessionUtils.chat(client(), SessionUtils.inMemoryService(), "s1");

        chat.chat("first question");
        chat.chat("second question");

        var second = prompts.get(1);
        assertThat(texts(second, MessageType.USER)).containsExactly("first question", "second question");
        assertThat(texts(second, MessageType.ASSISTANT)).containsExactly("reply-1");
    }

    @Test
    void shouldKeepSessionsApart() {
        var service = SessionUtils.inMemoryService();
        var client = client();
        var a = SessionUtils.chat(client, service, "a");
        var b = SessionUtils.chat(client, service, "b");

        a.chat("question of a");
        b.chat("question of b");

        assertThat(texts(prompts.get(1), MessageType.USER)).containsExactly("question of b");
        assertThat(a.history()).hasSize(2);
        assertThat(b.history()).hasSize(2);
    }

    @Test
    void shouldSendTheSystemPromptEveryTurnWithoutStoringIt() {
        var chat = SessionUtils.chat(client(), SessionUtils.inMemoryService(), "s1");

        chat.chat("be brief", "one");
        chat.chat("be brief", "two");

        assertThat(texts(prompts.get(0), MessageType.SYSTEM)).containsExactly("be brief");
        assertThat(texts(prompts.get(1), MessageType.SYSTEM)).containsExactly("be brief");
        assertThat(chat.history()).noneMatch(message -> message.getMessageType() == MessageType.SYSTEM);
    }

    @Test
    void shouldForgetTheHistoryAfterClear() {
        var chat = SessionUtils.chat(client(), SessionUtils.inMemoryService(), "s1");
        chat.chat("old question");

        chat.clear();
        chat.chat("new question");

        assertThat(texts(prompts.get(1), MessageType.USER)).containsExactly("new question");
    }

    @Test
    void shouldLimitTheHistoryWithAWindow() {
        var service = SessionUtils.inMemoryService();
        var chat = SessionUtils.chat(client(), service, SessionUtils.windowAdvisors(service, 2, 1), "s1");

        for (int i = 1; i <= 5; i++) {
            chat.chat("question " + i);
        }

        assertThat(chat.history().size()).isLessThan(10);
    }

    @Test
    void shouldReturnTheReportedTokens() {
        var chat = SessionUtils.chat(client(), SessionUtils.inMemoryService(), "s1");

        var reply = ChatUsageUtils.replyOf(chat.chatResponse(null, "hello"));

        assertThat(reply.text()).isEqualTo("reply-1");
        assertThat(reply.inputTokens()).isEqualTo(120);
        assertThat(reply.outputTokens()).isEqualTo(30);
    }
}
