package tungnn.tutor.java.sample.anthropic.agent;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.StructuredMessageCreateParams;
import com.anthropic.models.messages.StructuredOutputConfig;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.function.Function;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class WorkflowPatternsSample {

    public enum Route {
        BILLING,
        TECHNICAL,
        GENERAL
    }

    public record Plan(List<String> subtasks) {}

    public record Verdict(boolean pass, String feedback) {}

    public record Draft(String text, boolean accepted, int rounds) {}

    private static final int MAX_WORKERS = 4;

    private WorkflowPatternsSample() {}

    public static String chain(AnthropicClient client, String topic) {
        var outline = complete(client, "Write an outline of at most three bullet points.", topic);
        // a code check between steps stops a bad intermediate result from spreading
        if (outline.isBlank()) {
            throw new IllegalStateException("The outline step returned no text");
        }
        return complete(client, "Write one short paragraph that follows the outline.", outline);
    }

    public static String route(AnthropicClient client, String question) {
        var label = complete(
                client, "Classify the question. Answer with one word: BILLING, TECHNICAL or GENERAL.", question);
        var system = switch (parseRoute(label)) {
            case BILLING -> "You are a billing specialist. Answer briefly.";
            case TECHNICAL -> "You are a support engineer. Answer briefly.";
            case GENERAL -> "Answer briefly.";
        };
        return complete(client, system, question);
    }

    public static List<String> parallel(AnthropicClient client, String text, List<String> aspects) {
        return fanOut(aspects, aspect -> complete(client, "Review the text only for " + aspect + ". Be brief.", text));
    }

    public static String orchestrate(AnthropicClient client, String task) {
        var plan = completeAs(
                client, "Split the task into at most " + MAX_WORKERS + " independent subtasks.", task, Plan.class);
        // unlike parallel(), the subtasks come from the model, so cap them in code
        var subtasks = plan.subtasks().stream().limit(MAX_WORKERS).toList();
        var findings = fanOut(subtasks, subtask -> complete(client, "Do this subtask briefly.", subtask));
        return complete(
                client,
                "Combine the findings into one short answer to the task.",
                "Task: " + task + "\n\nFindings:\n" + String.join("\n", findings));
    }

    public static Draft evaluateAndOptimize(AnthropicClient client, String task, String criteria, int maxRounds) {
        var draft = complete(client, "Do the task.", task);
        for (int round = 1; ; round++) {
            var verdict = completeAs(
                    client, "Judge the draft strictly against these criteria: " + criteria, draft, Verdict.class);
            if (verdict.pass() || round >= maxRounds) {
                return new Draft(draft, verdict.pass(), round);
            }
            draft = complete(
                    client,
                    "Revise the draft to address the feedback. Return only the new draft.",
                    "Task: " + task + "\n\nDraft:\n" + draft + "\n\nFeedback:\n" + verdict.feedback());
        }
    }

    static Route parseRoute(String label) {
        var normalized = label.strip().toUpperCase(Locale.ROOT);
        for (var route : Route.values()) {
            if (normalized.equals(route.name())) {
                return route;
            }
        }
        return Route.GENERAL;
    }

    private static List<String> fanOut(List<String> inputs, Function<String, String> worker) {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var running = inputs.stream()
                    .map(input -> CompletableFuture.supplyAsync(() -> worker.apply(input), executor))
                    .toList();
            return running.stream().map(CompletableFuture::join).toList();
        }
    }

    private static MessageCreateParams.Builder request(String system, String prompt) {
        return MessageCreateParams.builder()
                .model(AnthropicSampleUtils.DEFAULT_MODEL)
                .maxTokens(1024)
                .system(system)
                .outputConfig(
                        OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                .addUserMessage(prompt);
    }

    private static String complete(AnthropicClient client, String system, String prompt) {
        var response = client.messages().create(request(system, prompt).build());
        requireComplete(response.stopReason().orElse(null));
        return AnthropicSampleUtils.text(response);
    }

    private static <T> T completeAs(AnthropicClient client, String system, String prompt, Class<T> type) {
        StructuredMessageCreateParams<T> params = request(system, prompt)
                .outputConfig(StructuredOutputConfig.<T>builder()
                        .format(type)
                        .effort(OutputConfig.Effort.LOW)
                        .build())
                .build();
        var response = client.messages().create(params);
        requireComplete(response.stopReason().orElse(null));
        return response.content().stream()
                .flatMap(block -> block.text().stream())
                .map(block -> block.text())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("The response has no text block"));
    }

    private static void requireComplete(StopReason stopReason) {
        if (!StopReason.END_TURN.equals(stopReason)) {
            throw new IllegalStateException("Workflow step did not finish: stop reason " + stopReason);
        }
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        System.out.println(chain(client, "Why Java records are useful"));
        System.out.println(route(client, "Why was I charged twice this month?"));
        System.out.println(
                parallel(client, "public int add(int a, int b) { return a - b; }", List.of("bugs", "style")));
        System.out.println(orchestrate(client, "Compare ArrayList and LinkedList."));
        System.out.println(evaluateAndOptimize(client, "Define JVM in one sentence.", "Mentions bytecode.", 2));
        client.close();
    }
}
