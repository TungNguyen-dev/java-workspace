package tungnn.tutor.java.claude;

import static org.assertj.core.api.Assertions.assertThat;

import com.anthropic.models.messages.MessageCountTokensParams;
import com.anthropic.models.messages.Model;
import com.anthropic.models.messages.OutputConfig;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.claude.config.ChatOptions;
import tungnn.tutor.java.claude.message.ClaudeMessageUtils;

class ClaudeParamsTest {
    record Answer(String text) {}

    @Test
    void shouldAcceptAnySdkModelOrItsId() {
        assertThat(ChatOptions.of(Model.CLAUDE_OPUS_4_8).model()).isEqualTo(Model.CLAUDE_OPUS_4_8);
        assertThat(ChatOptions.of("claude-haiku-5-5").model()).isEqualTo(Model.CLAUDE_HAIKU_5_5);
        assertThat(ChatOptions.defaults().model()).isEqualTo(Model.CLAUDE_OPUS_5_5);
    }

    @Test
    void shouldShareTheBuilderWithStructuredOutput() {
        var options = ChatOptions.defaults().withSystem("be brief", false).withEffort(OutputConfig.Effort.LOW);
        var params = ClaudeMessageUtils.builder(options)
                .outputConfig(Answer.class)
                .addUserMessage("hi")
                .build();
        assertThat(params.rawParams().system().orElseThrow().isString()).isTrue();
        assertThat(params.rawParams().outputConfig().orElseThrow().effort()).contains(OutputConfig.Effort.LOW);
    }

    @Test
    void shouldCountTokensWithTheSystemPrompt() {
        var params = MessageCountTokensParams.builder()
                .model(Model.CLAUDE_OPUS_5_5)
                .system("s")
                .addUserMessage("u")
                .build();
        assertThat(params.system()).isPresent();
    }
}
