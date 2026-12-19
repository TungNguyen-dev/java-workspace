package tungnn.tutor.java.ai.chat.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import tungnn.tutor.java.ai.config.LlmProvider;

class SpringAiLlmClientTest {
    @Test
    void chatShouldSendSystemAndUserMessages() {
        var model = new FakeChatModel("Xin chào");
        var client = LlmClientUtils.of(model, LlmProvider.OPENAI);
        var answer = client.chat("Be brief", "Hello");
        assertThat(answer).isEqualTo("Xin chào");
        var messages = model.prompts.getFirst().getInstructions();
        assertThat(messages).extracting(m -> m.getMessageType()).containsExactly(MessageType.SYSTEM, MessageType.USER);
        assertThat(messages.get(1).getText()).isEqualTo("Hello");
    }

    @Test
    void chatWithoutSystemShouldOnlySendUserMessage() {
        var model = new FakeChatModel("ok");
        var client = LlmClientUtils.of(model, LlmProvider.OPENAI);
        assertThat(client.chat("ping")).isEqualTo("ok");
        assertThat(model.prompts.getFirst().getInstructions())
                .extracting(m -> m.getMessageType())
                .containsExactly(MessageType.USER);
    }

    @Test
    void chatWithPromptShouldReturnRawResponse() {
        var client = LlmClientUtils.of(new FakeChatModel("raw"), LlmProvider.OLLAMA);
        var response = client.chatResponse(null, "hi");
        assertThat(response.getResult().getOutput().getText()).isEqualTo("raw");
    }

    @Test
    void chatShouldApplyPerCallOptions() {
        var model = new FakeChatModel("ok");
        var client = LlmClientUtils.of(model, LlmProvider.OPENAI);
        client.chat(null, "hi", ChatOptions.builder().model("override").temperature(0.2));
        assertThat(model.prompts.getFirst().getOptions().getModel()).isEqualTo("override");
        assertThat(model.prompts.getFirst().getOptions().getTemperature()).isEqualTo(0.2);
    }

    @Test
    void chatShouldConvertStructuredOutput() {
        var client = LlmClientUtils.of(new FakeChatModel("{\"name\":\"Tung\",\"age\":30}"), LlmProvider.OPENAI);
        var person = client.entity(null, "Who?", Person.class);
        assertThat(person).isEqualTo(new Person("Tung", 30));
    }

    @Test
    void modelShouldComeFromChatModelOptions() {
        var withModel = new FakeChatModel("ok") {
            @Override
            public ChatOptions getOptions() {
                return ChatOptions.builder().model("gpt-test").build();
            }
        };
        assertThat(LlmClientUtils.of(withModel, LlmProvider.OPENAI).model()).hasValue("gpt-test");
        assertThat(LlmClientUtils.of(new FakeChatModel("ok"), LlmProvider.OPENAI)
                        .model())
                .isEmpty();
    }

    private static class FakeChatModel implements ChatModel {
        private final String answer;
        private final List<Prompt> prompts = new ArrayList<>();

        FakeChatModel(String answer) {
            this.answer = answer;
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            prompts.add(prompt);
            return new ChatResponse(List.of(new Generation(new AssistantMessage(answer))));
        }
    }

    record Person(String name, int age) {}
}
