package tungnn.tutor.java.ai.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.annotation.Tool;
import tungnn.tutor.java.ai.advisor.usage.ChatUsageUtils;
import tungnn.tutor.java.ai.chat.session.SessionUtils;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.config.LlmClientProperties;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.model.factory.ChatModelUtils;
import tungnn.tutor.java.ai.provider.LlmEffort;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;

class ClaudeCliChatModelTest {

    private static final String PLAIN_REPLY = """
        echo '{"type":"result","subtype":"success","is_error":false,"stop_reason":"end_turn","result":"reply","total_cost_usd":0.5,"usage":{"input_tokens":3,"output_tokens":4}}'
        """;

    @TempDir
    Path dir;

    @BeforeEach
    void requirePosix() {
        assumeTrue(!System.getProperty("os.name").toLowerCase().contains("win"));
    }

    private ClaudeCliChatModel model(String body) throws IOException {
        var script = dir.resolve("claude-stub.sh");
        Files.writeString(script, """
            #!/bin/sh
            n=$(( $(cat "%1$s/count" 2>/dev/null || echo 0) + 1 ))
            echo $n > "%1$s/count"
            cat > "%1$s/stdin-$n.txt"
            echo "$@" > "%1$s/args-$n.txt"
            """.formatted(dir) + body);
        Files.setPosixFilePermissions(script, PosixFilePermissions.fromString("rwxr-xr-x"));
        return new ClaudeCliChatModel(
                new ClaudeCliOptions(script.toString(), "sonnet", "medium", Duration.ofSeconds(30), dir));
    }

    private String file(String name) throws IOException {
        return Files.readString(dir.resolve(name));
    }

    @Test
    void shouldSendTheWholeConversationAsATranscript() throws IOException {
        var client = LlmClientUtils.of(model(PLAIN_REPLY), LlmProvider.CLAUDE_CHAT);
        var chat = SessionUtils.chat(client, SessionUtils.inMemoryService(), "s1");

        chat.chat("first question");
        chat.chat("second question");

        assertThat(file("stdin-1.txt")).isEqualTo("first question");
        assertThat(file("stdin-2.txt"))
                .contains("<conversation_history>")
                .contains("<user>\nfirst question\n</user>")
                .contains("<assistant>\nreply\n</assistant>")
                .contains("<current_message>\nsecond question\n</current_message>");
    }

    @Test
    void shouldLetTheRequestOptionsOverrideTheDefaults() throws IOException {
        var client = LlmClientUtils.of(model(PLAIN_REPLY), LlmProvider.CLAUDE_CHAT);

        var text = client.chatClient()
                .prompt()
                .user("hi")
                .options(ClaudeCliChatOptions.builder().model("haiku").effort("low"))
                .call()
                .content();

        assertThat(text).isEqualTo("reply");
        assertThat(file("args-1.txt")).contains("--model haiku").contains("--effort low");
    }

    @Test
    void shouldKeepTheDefaultsWhenTheRequestHasNoOptions() throws IOException {
        var client = LlmClientUtils.of(model(PLAIN_REPLY), LlmProvider.CLAUDE_CHAT);

        client.chat("hi");

        assertThat(file("args-1.txt")).contains("--model sonnet").contains("--effort medium");
    }

    public static class Calculator {
        static final List<String> CALLS = new ArrayList<>();

        @Tool(description = "Adds two numbers")
        public int add(int a, int b) {
            CALLS.add(a + "+" + b);
            return a + b;
        }
    }

    @Test
    void shouldRunJavaToolsThroughTheStructuredOutput() throws IOException {
        Calculator.CALLS.clear();
        var client = LlmClientUtils.of(model("""
            if [ "$n" = "1" ]; then
              echo '{"type":"result","subtype":"success","is_error":false,"stop_reason":"tool_use","result":"x","structured_output":{"answer":"","tool_calls":[{"name":"add","arguments":{"a":2,"b":3}}]},"usage":{"input_tokens":1,"output_tokens":1}}'
            else
              echo '{"type":"result","subtype":"success","is_error":false,"stop_reason":"tool_use","result":"x","structured_output":{"answer":"The sum is 5"},"usage":{"input_tokens":1,"output_tokens":1}}'
            fi
            """), LlmProvider.CLAUDE_CHAT);

        var response = client.chatClient()
                .prompt()
                .user("2+3?")
                .tools(new Calculator())
                .call()
                .chatResponse();

        assertThat(response.getResult().getOutput().getText()).isEqualTo("The sum is 5");
        assertThat(response.getResult().getMetadata().getFinishReasonCategory())
                .isEqualTo(org.springframework.ai.chat.metadata.FinishReasonCategory.COMPLETED);
        assertThat(Calculator.CALLS).containsExactly("2+3");
        assertThat(file("args-1.txt")).contains("--json-schema");
        assertThat(file("stdin-2.txt"))
                .contains("<tool_call")
                .contains("<tool_result")
                .contains("5");
    }

    private static final String TWO_TOOL_ROUNDS = """
        call='{"type":"result","subtype":"success","is_error":false,"stop_reason":"tool_use","result":"x","structured_output":{"answer":"","tool_calls":[{"name":"add","arguments":{"a":2,"b":3}}]},"total_cost_usd":0.25,"usage":{"input_tokens":10,"output_tokens":2,"cache_read_input_tokens":4}}'
        """;

    @Test
    void shouldReportTheCostOfEveryToolRound() throws IOException {
        var client = LlmClientUtils.of(model(TWO_TOOL_ROUNDS + """
            if [ "$n" -lt "3" ]; then
              echo "$call"
            else
              echo '{"type":"result","subtype":"success","is_error":false,"stop_reason":"tool_use","result":"x","structured_output":{"answer":"done"},"total_cost_usd":0.5,"usage":{"input_tokens":10,"output_tokens":2,"cache_read_input_tokens":4}}'
            fi
            """), LlmProvider.CLAUDE_CHAT);

        var response = client.chatClient()
                .prompt()
                .user("2+3?")
                .tools(new Calculator())
                .call()
                .chatResponse();
        var reply = ChatUsageUtils.replyOf(response);

        assertThat(reply.costUsd()).isEqualTo(1.0);
        assertThat(reply.inputTokens()).isEqualTo(42);
        assertThat(reply.cacheReadTokens()).isEqualTo(12);
        assertThat(reply.outputTokens()).isEqualTo(6);
        var ids = Pattern.compile("<tool_call id=\"([^\"]+)\"")
                .matcher(file("stdin-3.txt"))
                .results()
                .map(match -> match.group(1))
                .toList();
        assertThat(ids).hasSize(2).doesNotHaveDuplicates();
    }

    @Test
    void shouldReportTheCostOfEveryToolRoundWhenStreaming() throws IOException {
        var client = LlmClientUtils.of(model(TWO_TOOL_ROUNDS + """
            if [ "$n" = "1" ]; then
              echo "$call"
            else
              echo '{"type":"result","subtype":"success","is_error":false,"stop_reason":"tool_use","result":"x","structured_output":{"answer":"done"},"total_cost_usd":0.5,"usage":{"input_tokens":10,"output_tokens":2}}'
            fi
            """), LlmProvider.CLAUDE_CHAT);

        var responses = client.chatClient().prompt().user("2+3?").tools(new Calculator()).stream()
                .chatResponse()
                .collectList()
                .block();

        assertThat(ChatUsageUtils.replyOf(responses.getLast()).costUsd()).isEqualTo(0.75);
    }

    @Test
    void shouldKeepTheCostOfEarlierRoundsWhenALaterRoundFails() throws IOException {
        var client = LlmClientUtils.of(model(TWO_TOOL_ROUNDS + """
            if [ "$n" = "1" ]; then
              echo "$call"
            else
              echo '{"type":"result","subtype":"error_max_turns","is_error":true,"total_cost_usd":0.5,"usage":{"input_tokens":10,"output_tokens":2}}'
            fi
            """), LlmProvider.CLAUDE_CHAT);
        var request = client.chatClient().prompt().user("2+3?").tools(new Calculator());

        assertThatThrownBy(() -> request.call().chatResponse()).isInstanceOfSatisfying(ChatModelFailure.class, e -> {
            assertThat(ChatUsageUtils.replyOf(e.partial()).costUsd()).isEqualTo(0.75);
            assertThat(ChatUsageUtils.replyOf(e.partial()).inputTokens()).isEqualTo(24);
        });
    }

    @Test
    void shouldStreamTheTextThenTheUsage() throws IOException {
        var model = model("""
            echo '{"type":"stream_event","event":{"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"1 2 "}}}'
            echo '{"type":"stream_event","event":{"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"3"}}}'
            echo '{"stop_reason":"end_turn","total_cost_usd":0.5,"usage":{"input_tokens":3,"output_tokens":4},"is_error":false,"subtype":"success","result":"1 2 3","type":"result"}'
            """);

        var responses =
                model.stream(new Prompt(new UserMessage("count"))).collectList().block();

        assertThat(responses).hasSize(3);
        assertThat(responses.get(0).getResult().getOutput().getText()).isEqualTo("1 2 ");
        assertThat(responses.get(1).getResult().getOutput().getText()).isEqualTo("3");
        assertThat(responses.get(2).getResult().getOutput().getText()).isEmpty();
        assertThat(responses.get(2).getMetadata().getUsage().getCompletionTokens())
                .isEqualTo(4);
        assertThat(responses.stream()
                        .map(r -> r.getResult().getOutput().getText())
                        .collect(java.util.stream.Collectors.joining()))
                .isEqualTo("1 2 3");
        assertThat(file("args-1.txt")).contains("stream-json").contains("--include-partial-messages");
    }

    @Test
    void shouldBuildTheModelFromProviderPropertiesWithEffort() {
        var properties = LlmClientProperties.fromEnv(
                new LlmSettings(LlmProvider.CLAUDE_CHAT, LlmModel.CLAUDE_OPUS_5_5, LlmEffort.LOW, null), key -> null);

        var model = (ClaudeCliChatModel) ChatModelUtils.create(properties);

        assertThat(model.options().model()).isEqualTo(LlmModel.CLAUDE_OPUS_5_5.id());
        assertThat(model.options().effort()).isEqualTo("low");
        assertThat(model.maxToolRounds()).isNull();
    }

    @Test
    void shouldReadTheToolRoundLimitFromTheEnvironment() {
        var properties = LlmClientProperties.fromEnv(
                LlmProvider.CLAUDE_CHAT, "sonnet", key -> "CLAUDE_CLI_MAX_TOOL_ROUNDS".equals(key) ? "3" : null);

        var model = (ClaudeCliChatModel) ChatModelUtils.create(properties);

        assertThat(model.maxToolRounds()).isEqualTo(3);
    }

    @Test
    void shouldRejectAnInvalidToolRoundLimit() {
        for (var raw : List.of("0", "abc")) {
            var properties = LlmClientProperties.fromEnv(
                    LlmProvider.CLAUDE_CHAT, "sonnet", key -> "CLAUDE_CLI_MAX_TOOL_ROUNDS".equals(key) ? raw : null);

            assertThatThrownBy(() -> ChatModelUtils.create(properties))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("CLAUDE_CLI_MAX_TOOL_ROUNDS");
        }
    }

    private static final String ALWAYS_TOOL_CALLS = TWO_TOOL_ROUNDS + "echo \"$call\"\n";

    @Test
    void shouldStopTheToolLoopAfterTheRoundLimitAndKeepItsCost() throws IOException {
        Calculator.CALLS.clear();
        var model = model(ALWAYS_TOOL_CALLS);
        var client = LlmClientUtils.of(new ClaudeCliChatModel(model.options(), 2), LlmProvider.CLAUDE_CHAT);
        var request = client.chatClient().prompt().user("2+3?").tools(new Calculator());

        assertThatThrownBy(() -> request.call().chatResponse()).isInstanceOfSatisfying(ChatModelFailure.class, e -> {
            assertThat(e.original()).isInstanceOf(ToolRoundLimitException.class);
            assertThat(ChatUsageUtils.replyOf(e.partial()).costUsd()).isEqualTo(0.75);
            assertThat(ChatUsageUtils.replyOf(e.partial()).inputTokens()).isEqualTo(42);
        });
        assertThat(Calculator.CALLS).hasSize(2);
    }

    @Test
    void shouldLetTheRequestOptionsSetTheToolRoundLimit() throws IOException {
        Calculator.CALLS.clear();
        var client = LlmClientUtils.of(model(ALWAYS_TOOL_CALLS), LlmProvider.CLAUDE_CHAT);
        var request = client.chatClient()
                .prompt()
                .user("2+3?")
                .options(ClaudeCliChatOptions.builder().maxToolRounds(1))
                .tools(new Calculator());

        assertThatThrownBy(() -> request.call().chatResponse())
                .isInstanceOfSatisfying(
                        ChatModelFailure.class,
                        e -> assertThat(e.original()).isInstanceOf(ToolRoundLimitException.class));
        assertThat(Calculator.CALLS).hasSize(1);
    }

    @Test
    void shouldFinishWhenTheAnswerComesWithinTheRoundLimit() throws IOException {
        var model = model(TWO_TOOL_ROUNDS + """
            if [ "$n" -lt "3" ]; then
              echo "$call"
            else
              echo '{"type":"result","subtype":"success","is_error":false,"stop_reason":"tool_use","result":"x","structured_output":{"answer":"done"},"total_cost_usd":0.5,"usage":{"input_tokens":10,"output_tokens":2}}'
            fi
            """);
        var client = LlmClientUtils.of(new ClaudeCliChatModel(model.options(), 2), LlmProvider.CLAUDE_CHAT);

        var text = client.chatClient()
                .prompt()
                .user("2+3?")
                .tools(new Calculator())
                .call()
                .content();

        assertThat(text).isEqualTo("done");
    }
}
