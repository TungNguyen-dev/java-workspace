package tungnn.tutor.java.embedding.rag;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.ai.util.LlmClientUtils;
import tungnn.tutor.java.embedding.support.FakeEmbeddingModel;

class RagAssistantTest {
    @Test
    void shouldSendRetrievedContextToTheModelAndReturnSources() {
        var store = SimpleVectorStore.builder(new FakeEmbeddingModel()).build();
        store.add(List.of(
                new Document("Paracetamol is dosed at 500 mg every six hours.", java.util.Map.of("source", "med.md")),
                new Document("Pasta is boiled in salted water.", java.util.Map.of("source", "food.md"))));
        var prompts = new ArrayList<Prompt>();
        ChatModel chatModel = prompt -> {
            prompts.add(prompt);
            return new ChatResponse(List.of(new Generation(new AssistantMessage("500 mg"))));
        };
        var llm = LlmClientUtils.of(chatModel, LlmProvider.OLLAMA);

        var answer = new RagAssistant(llm, store, 1, 0.0).ask("What is the paracetamol dose?");

        assertThat(answer.answer()).isEqualTo("500 mg");
        assertThat(answer.sources()).hasSize(1);
        assertThat(answer.sources().getFirst().source()).isEqualTo("med.md");
        assertThat(prompts.getFirst().getContents()).contains("Paracetamol is dosed at 500 mg");
    }
}
