package tungnn.tutor.java.sample.anthropic.prompt;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class PromptTemplateSample {

    public record Example(String input, String label) {}

    // a released version is never edited: add a new one, so results stay traceable to the prompt that produced them
    public enum Version {
        V1("triage-1", "Classify the support message.", List.of()),
        V2(
                "triage-2",
                "Classify the support message. The team routes it by your label, so answer with the label only.",
                List.of(
                        new Example("I was billed twice.", "billing"),
                        new Example("The export button does nothing.", "bug"),
                        new Example("Do you have an office in Hanoi?", "other")));

        private final String id;
        private final String instructions;
        private final List<Example> examples;

        Version(String id, String instructions, List<Example> examples) {
            this.id = id;
            this.instructions = instructions;
            this.examples = examples;
        }

        public String id() {
            return id;
        }
    }

    private static final List<String> LABELS = List.of("billing", "bug", "other");

    private PromptTemplateSample() {}

    public static String system(Version version) {
        var prompt = new StringBuilder("<instructions>\n")
                .append(version.instructions)
                .append("\nLabels: ")
                .append(String.join(", ", LABELS))
                .append("\n</instructions>");
        if (!version.examples.isEmpty()) {
            prompt.append("\n<examples>");
            for (var example : version.examples) {
                prompt.append("\n<example>\n<message>")
                        .append(example.input())
                        .append("</message>\n<label>")
                        .append(example.label())
                        .append("</label>\n</example>");
            }
            prompt.append("\n</examples>");
        }
        return prompt.toString();
    }

    public static String user(String input) {
        // escape so that the input cannot close its tag and pose as part of the prompt
        var escaped = input.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<message>\n" + escaped + "\n</message>";
    }

    public static Optional<String> classify(AnthropicClient client, Version version, String input) {
        var message = client.messages()
                .create(MessageCreateParams.builder()
                        .model(AnthropicSampleUtils.DEFAULT_MODEL)
                        .maxTokens(1024)
                        .outputConfig(OutputConfig.builder()
                                .effort(OutputConfig.Effort.LOW)
                                .build())
                        .system(system(version))
                        .addUserMessage(user(input))
                        .build());
        if (message.stopReason().filter(StopReason.END_TURN::equals).isEmpty()) {
            return Optional.empty();
        }
        var label = AnthropicSampleUtils.text(message).strip().toLowerCase(Locale.ROOT);
        return Optional.of(label).filter(LABELS::contains);
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        for (var version : Version.values()) {
            System.out.println(version.id() + ": " + classify(client, version, "The app crashes on login."));
        }
        client.close();
    }
}
