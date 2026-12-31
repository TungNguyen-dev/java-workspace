package tungnn.tutor.java.sample.anthropic.prompt;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.CitationsConfigParam;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.DocumentBlockParam;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.TextBlock;
import com.anthropic.models.messages.TextBlockParam;
import java.util.ArrayList;
import java.util.List;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class CitationSample {

    public record Document(String title, String text) {}

    public record Source(String title, String quote, long start, long end) {}

    public record Claim(String text, List<Source> sources) {}

    private CitationSample() {}

    public static List<Claim> ask(AnthropicClient client, List<Document> documents, String question) {
        var content = new ArrayList<ContentBlockParam>();
        for (var document : documents) {
            content.add(ContentBlockParam.ofDocument(DocumentBlockParam.builder()
                    .textSource(document.text())
                    .title(document.title())
                    // either every document of a request has citations enabled or none does
                    .citations(CitationsConfigParam.builder().enabled(true).build())
                    .build()));
        }
        // documents first, question last: it helps with long inputs and keeps the documents cacheable
        content.add(
                ContentBlockParam.ofText(TextBlockParam.builder().text(question).build()));

        // citations cannot be combined with output_config.format
        var message = client.messages()
                .create(MessageCreateParams.builder()
                        .model(AnthropicSampleUtils.DEFAULT_MODEL)
                        .maxTokens(1024)
                        .outputConfig(OutputConfig.builder()
                                .effort(OutputConfig.Effort.LOW)
                                .build())
                        .addUserMessageOfContentBlockParams(content)
                        .build());
        if (message.stopReason().filter(StopReason.END_TURN::equals).isEmpty()) {
            throw new IllegalStateException(
                    "Answer is incomplete, stop reason: " + message.stopReason().orElse(null));
        }
        return message.content().stream()
                .flatMap(block -> block.text().stream())
                .map(CitationSample::claim)
                .toList();
    }

    private static Claim claim(TextBlock block) {
        var sources = block.citations().orElse(List.of()).stream()
                // plain-text documents are cited by character range, PDFs by page, custom content by block
                .flatMap(citation -> citation.charLocation().stream())
                .map(location -> new Source(
                        location.documentTitle().orElse(""),
                        location.citedText(),
                        location.startCharIndex(),
                        location.endCharIndex()))
                .toList();
        return new Claim(block.text(), sources);
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        var policy = new Document("Refund policy", "Refunds are possible for 30 days. Shipping is not refunded.");
        for (var claim : ask(client, List.of(policy), "Can I get my shipping cost back?")) {
            System.out.println(claim);
        }
        client.close();
    }
}
