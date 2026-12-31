package tungnn.tutor.java.sample.anthropic.agent;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.Tool;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;
import tungnn.tutor.java.sample.anthropic.tool.ToolUseSample;

public final class AgentLoopSample {

    public enum Outcome {
        COMPLETED,
        TURN_LIMIT,
        TRUNCATED,
        REFUSED,
        CONTEXT_FULL,
        UNEXPECTED_STOP
    }

    public record Result(Outcome outcome, String text, int turns) {}

    private AgentLoopSample() {}

    public static Result run(
            AnthropicClient client,
            String task,
            List<Tool> tools,
            Map<String, Function<Map<?, ?>, String>> handlers,
            int maxTurns) {
        if (maxTurns < 1) {
            throw new IllegalArgumentException("maxTurns must be at least 1");
        }
        // append-only: editing tools, system or earlier messages invalidates the replayed thinking blocks
        var params = MessageCreateParams.builder()
                .model(AnthropicSampleUtils.DEFAULT_MODEL)
                .maxTokens(1024)
                .system("Use the tools to get facts. Call independent tools in the same turn.")
                .outputConfig(
                        OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                .addUserMessage(task);
        tools.forEach(params::addTool);

        for (int turn = 1; ; turn++) {
            var response = client.messages().create(params.build());
            var text = AnthropicSampleUtils.text(response);
            var stopReason = response.stopReason().orElse(null);
            var continues = StopReason.TOOL_USE.equals(stopReason) || StopReason.PAUSE_TURN.equals(stopReason);
            if (!continues) {
                return new Result(outcome(stopReason), text, turn);
            }
            // checked before running tools, so that no side effect happens whose result is never used
            if (turn >= maxTurns) {
                return new Result(Outcome.TURN_LIMIT, text, turn);
            }
            params.addMessage(response.toParam());
            if (StopReason.TOOL_USE.equals(stopReason)) {
                params.addUserMessageOfContentBlockParams(ToolUseSample.runTools(response, handlers));
            }
        }
    }

    private static Outcome outcome(StopReason stopReason) {
        if (StopReason.END_TURN.equals(stopReason) || StopReason.STOP_SEQUENCE.equals(stopReason)) {
            return Outcome.COMPLETED;
        }
        if (StopReason.MAX_TOKENS.equals(stopReason)) {
            return Outcome.TRUNCATED;
        }
        if (StopReason.REFUSAL.equals(stopReason)) {
            return Outcome.REFUSED;
        }
        if (StopReason.MODEL_CONTEXT_WINDOW_EXCEEDED.equals(stopReason)) {
            return Outcome.CONTEXT_FULL;
        }
        return Outcome.UNEXPECTED_STOP;
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        var result = run(
                client,
                "Which is warmer now, Hanoi or Oslo, and what is the UTC offset there?",
                ToolUseSample.tools(),
                ToolUseSample.handlers(),
                5);
        System.out.println(result.outcome() + " after " + result.turns() + " turns: " + result.text());
        client.close();
    }
}
