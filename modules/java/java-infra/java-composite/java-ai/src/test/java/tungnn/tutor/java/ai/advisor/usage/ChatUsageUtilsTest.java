package tungnn.tutor.java.ai.advisor.usage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

class ChatUsageUtilsTest {

    private static ChatResponse response(
            AssistantMessage message, ChatGenerationMetadata generation, DefaultUsage usage) {
        return ChatResponse.builder()
                .generations(List.of(new Generation(message, generation)))
                .metadata(ChatResponseMetadata.builder().usage(usage).build())
                .build();
    }

    @Test
    void shouldNotCountCachedTokensTwice() {
        var usage = new DefaultUsage(5000, 200, 5200, null, 4000L, 800L);

        var reply = ChatUsageUtils.replyOf(response(
                new AssistantMessage("hi"), ChatGenerationMetadata.builder().build(), usage));

        assertThat(reply.text()).isEqualTo("hi");
        assertThat(reply.inputTokens()).isEqualTo(5000);
        assertThat(reply.cacheReadTokens()).isEqualTo(4000);
        assertThat(reply.outputTokens()).isEqualTo(200);
    }

    @Test
    void shouldReportTruncatedAndFilteredFinishReasons() {
        var usage = new DefaultUsage(10, 5);
        var truncated = ChatGenerationMetadata.builder()
                .finishReasonCategory(FinishReasonCategory.TRUNCATED)
                .build();
        var filtered = ChatGenerationMetadata.builder()
                .finishReasonCategory(FinishReasonCategory.FILTERED)
                .build();

        var truncatedReply = ChatUsageUtils.replyOf(response(new AssistantMessage("a"), truncated, usage));
        var filteredReply = ChatUsageUtils.replyOf(response(new AssistantMessage("b"), filtered, usage));
        var plainReply = ChatUsageUtils.replyOf(response(
                new AssistantMessage("c"), ChatGenerationMetadata.builder().build(), usage));

        assertThat(truncatedReply.truncated()).isTrue();
        assertThat(filteredReply.filtered()).isTrue();
        assertThat(plainReply.finishReason()).isNull();
        assertThat(plainReply.truncated()).isFalse();
    }

    @Test
    void shouldExposeReasoningText() {
        var message = AssistantMessage.builder()
                .reasoning(ReasoningPart.of("first"))
                .reasoning(ReasoningPart.of("second"))
                .content("answer")
                .build();

        var reply = ChatUsageUtils.replyOf(
                response(message, ChatGenerationMetadata.builder().build(), new DefaultUsage(1, 1)));

        assertThat(reply.text()).isEqualTo("answer");
        assertThat(reply.reasoning()).isEqualTo("first\nsecond");
    }

    @Test
    void shouldHaveNoReasoningWhenAbsent() {
        var reply = ChatUsageUtils.replyOf(response(
                new AssistantMessage("x"), ChatGenerationMetadata.builder().build(), new DefaultUsage(1, 1)));

        assertThat(reply.reasoning()).isNull();
    }
}
