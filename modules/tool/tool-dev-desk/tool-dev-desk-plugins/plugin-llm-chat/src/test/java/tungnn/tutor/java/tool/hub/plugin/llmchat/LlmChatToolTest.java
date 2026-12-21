package tungnn.tutor.java.tool.hub.plugin.llmchat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.llm.LlmChatService;

class LlmChatToolTest {

    private final List<Prompt> prompts = new ArrayList<>();

    private LlmChatTool tool() {
        ChatModel model = prompt -> {
            prompts.add(prompt);
            return new ChatResponse(List.of(new Generation(new AssistantMessage("answer " + prompts.size()))));
        };
        return new LlmChatTool(new LlmChatService((settings, env) -> LlmClientUtils.of(model, settings.provider())));
    }

    private static Map<String, Object> input(Object... extra) {
        var in = new java.util.HashMap<String, Object>();
        in.put("provider", "deepseek");
        in.put("model", "deepseek-v4-flash");
        in.put("message", "hello");
        for (int i = 0; i < extra.length; i += 2) {
            in.put((String) extra[i], extra[i + 1]);
        }
        return in;
    }

    @Test
    void shouldAnswerASingleMessage() throws ToolException {
        var result = tool().execute(null, input("system", "be brief"));

        assertThat(result.success()).isTrue();
        assertThat(result.data()).isEqualTo("answer 1");
        assertThat(result.message()).contains("deepseek:");
        assertThat(prompts.getFirst().getInstructions()).hasSize(2);
    }

    @Test
    void shouldKeepTheEarlierTurnsOfANamedConversation() throws ToolException {
        var tool = tool();

        tool.execute(null, input("conversation", "c1", "message", "first"));
        tool.execute(null, input("conversation", "c1", "message", "second"));

        assertThat(prompts.get(1).getContents()).contains("first").contains("second");
    }

    @Test
    void shouldForgetTheTurnsOnReset() throws ToolException {
        var tool = tool();

        tool.execute(null, input("conversation", "c2", "message", "first"));
        tool.execute(null, input("conversation", "c2", "message", "second", "reset", true));

        assertThat(prompts.get(1).getContents()).doesNotContain("first");
    }

    @Test
    void shouldKeepConversationsApart() throws ToolException {
        var tool = tool();

        tool.execute(null, input("conversation", "a", "message", "alpha"));
        tool.execute(null, input("conversation", "b", "message", "beta"));

        assertThat(prompts.get(1).getContents()).doesNotContain("alpha");
    }

    @Test
    void shouldRejectAModelTheProviderDoesNotRun() {
        assertThatThrownBy(() -> tool().execute(null, input("model", "qwen3-4b")))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("does not run");
    }

    @Test
    void shouldAskForAMessage() {
        assertThatThrownBy(() -> tool().execute(null, input("message", " "))).isInstanceOf(ToolException.class);
    }

    @Test
    void shouldNarrowModelsAndEffortsToTheirController() {
        var params = tool().params();

        var model = params.stream()
                .filter(p -> p.name().equals("model"))
                .findFirst()
                .orElseThrow();
        var effort = params.stream()
                .filter(p -> p.name().equals("effort"))
                .findFirst()
                .orElseThrow();
        assertThat(model.optionsBy()).isEqualTo("provider");
        assertThat(model.allowedOptions("ollama")).contains(List.of("qwen3-4b"));
        assertThat(effort.optionsBy()).isEqualTo("model");
        assertThat(effort.allowedOptions("qwen3-4b")).contains(List.of());
        assertThat(params).extracting(ParamSpec::name).contains("system", "message", "conversation");
    }
}
