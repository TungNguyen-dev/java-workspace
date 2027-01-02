package tungnn.tutor.java.ai.log;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import tungnn.tutor.java.ai.advisor.usage.ChatReply;
import tungnn.tutor.java.ai.model.TextChatModel;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.claude.cli.ClaudeCliSkillRequest;

class LlmCallLogUtilsTest {

    private static String format(Prompt prompt, ChatOptions defaults, LlmCallLogUtils.Answer answer) {
        return LlmCallLogUtils.formatChat(new LlmCallLogUtils.ChatCall(
                7,
                "chat",
                LlmCallLogUtils.Status.OK,
                LlmProvider.ANTHROPIC,
                defaults,
                prompt,
                answer,
                Duration.ofMillis(1500),
                null));
    }

    private static LlmCallLogUtils.Answer answer(String text) {
        return new LlmCallLogUtils.Answer(ChatReply.withoutUsage(text), text, "", List.of());
    }

    @Test
    void shouldPutTheMetadataBeforeTheContent() {
        var assistant = AssistantMessage.builder()
                .content("calling")
                .toolCalls(List.of(new AssistantMessage.ToolCall("c1", "function", "add", "{\"a\":2}")))
                .build();
        var tool = ToolResponseMessage.builder()
                .responses(List.of(new ToolResponseMessage.ToolResponse("c1", "add", "five")))
                .build();
        var prompt = new Prompt(
                List.of(new SystemMessage("be brief"), new UserMessage("line one\nline two"), assistant, tool),
                ChatOptions.builder().model("m1").temperature(0.2).maxTokens(10).build());
        var reply = new LlmCallLogUtils.Answer(
                new ChatReply(null, 10L, 4L, 5L, 2L, 0.5),
                "the reply",
                "thinking hard",
                List.of(new AssistantMessage.ToolCall("c2", "function", "search", "{\"q\":\"x\"}")));

        var record = format(prompt, null, reply);

        assertThat(record)
                .startsWith("LLM call #7 chat OK\nprovider: anthropic\nmodel: m1\n")
                .contains("options: temperature 0.2, maxTokens 10, effort n/a")
                .contains("tools: none")
                .contains("messages: 4 (system 1, user 1, assistant 1, tool 1)")
                .contains("elapsed: 1500 ms")
                .contains("tokens: input 10, cacheRead 4, output 5, thinking 2")
                .contains("cost: $0.500000")
                .doesNotContain("error:")
                .contains("===== user =====\nline one\nline two\n")
                .contains("[tool call add c1]\n{\"a\":2}")
                .contains("[tool result add c1]\nfive")
                .contains("===== reply =====\nthe reply\n[tool call search c2]\n{\"q\":\"x\"}")
                .endsWith("===== end of LLM call #7 =====")
                .containsSubsequence(
                        "finish:",
                        "===== system =====",
                        "===== user =====",
                        "===== assistant =====",
                        "===== tool =====",
                        "===== reasoning =====",
                        "===== reply =====");
    }

    @Test
    void shouldFallBackToTheDefaultOptions() {
        var record = format(
                new Prompt("hi"),
                AnthropicChatOptions.builder()
                        .model("claude")
                        .effort(com.anthropic.models.messages.OutputConfig.Effort.HIGH)
                        .build(),
                answer("ok"));

        assertThat(record).contains("model: claude\n").contains("effort high");
    }

    @Test
    void shouldNotLeakKeysOrHeadersOfTheOptions() {
        var options = OpenAiChatOptions.builder()
                .model("gpt")
                .apiKey("sk-secret-key")
                .customHeaders(Map.of("Authorization", "Bearer secret-token"))
                .build();

        var record = format(new Prompt("hi", options), options, answer("ok"));

        assertThat(record).doesNotContain("secret").doesNotContain("Authorization");
    }

    @Test
    void shouldFormatASkillRun() {
        var request = ClaudeCliSkillRequest.of("my-skill", "translate it", "use the glossary", Path.of("/work"));

        var record = LlmCallLogUtils.formatSkill(
                3,
                request,
                "opus",
                "high",
                new ClaudeCliResult("done\nfully", "end_turn", 0.25, 1, 3, 0, 2, 4, 1, null),
                Duration.ofSeconds(2),
                null);

        assertThat(record)
                .startsWith("LLM call #3 skill OK\nskill: my-skill\n")
                .contains("model: opus")
                .contains("effort: high")
                .contains("workDir: " + Path.of("/work").toAbsolutePath())
                .contains("tokens: input 7, cacheRead 2, output 3, thinking 0")
                .contains("cost: $0.250000")
                .contains("permissionDenials: 1")
                .containsSubsequence(
                        "finish: end_turn",
                        "===== system =====\nuse the glossary\n",
                        "===== user =====\ntranslate it\n",
                        "===== reply =====\ndone\nfully\n",
                        "===== end of LLM call #3 =====");
    }

    @Test
    void shouldFormatAFailedSkillRunWithoutAResult() {
        var request = ClaudeCliSkillRequest.of("my-skill", "translate it", null, Path.of("/work"));

        var record = LlmCallLogUtils.formatSkill(
                4, request, "opus", "high", null, Duration.ZERO, new IllegalStateException("no claude"));

        assertThat(record)
                .startsWith("LLM call #4 skill FAILED\n")
                .contains("cost: n/a")
                .contains("error: java.lang.IllegalStateException: no claude");
    }

    @Test
    void shouldNotWrapTwiceNorWrapTheTextAdapter() {
        ChatModel model = prompt -> null;
        var wrapped = LlmCallLogUtils.wrap(model, LlmProvider.OPENAI);
        var text = new TextChatModel((system, user) -> user);

        assertThat(wrapped).isInstanceOf(LlmCallLoggingChatModel.class);
        assertThat(LlmCallLogUtils.wrap(wrapped, LlmProvider.OPENAI)).isSameAs(wrapped);
        assertThat(LlmCallLogUtils.wrap(text, LlmProvider.OPENAI)).isSameAs(text);
    }
}
