package tungnn.tutor.java.ai.model;

import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

public final class TextChatModel implements ChatModel {

    private final BiFunction<String, String, String> answer;

    public TextChatModel(BiFunction<String, String, String> answer) {
        this.answer = Objects.requireNonNull(answer, "answer must not be null");
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        var system = prompt.getInstructions().stream()
                .filter(SystemMessage.class::isInstance)
                .map(message -> message.getText())
                .reduce((left, right) -> left + "\n\n" + right)
                .orElse(null);
        var user = prompt.getInstructions().stream()
                .filter(UserMessage.class::isInstance)
                .map(message -> message.getText())
                .reduce((left, right) -> right)
                .orElse(null);
        var text = answer.apply(system, user);
        return ChatResponse.builder()
                .generations(List.of(new Generation(new AssistantMessage(text))))
                .build();
    }

    @Override
    public ChatOptions getOptions() {
        return ChatOptions.builder().build();
    }
}
