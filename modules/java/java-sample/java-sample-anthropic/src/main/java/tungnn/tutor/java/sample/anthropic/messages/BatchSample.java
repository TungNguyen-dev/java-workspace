package tungnn.tutor.java.sample.anthropic.messages;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.batches.BatchCreateParams;
import com.anthropic.models.messages.batches.MessageBatch;
import com.anthropic.models.messages.batches.MessageBatchResult;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class BatchSample {

    private BatchSample() {}

    public static MessageBatch submit(AnthropicClient client, Map<String, String> promptsById) {
        var batch = BatchCreateParams.builder();
        promptsById.forEach((customId, prompt) -> batch.addRequest(BatchCreateParams.Request.builder()
                .customId(customId)
                .params(BatchCreateParams.Request.Params.builder()
                        .model(AnthropicSampleUtils.DEFAULT_MODEL)
                        .maxTokens(1024)
                        .outputConfig(OutputConfig.builder()
                                .effort(OutputConfig.Effort.LOW)
                                .build())
                        .addUserMessage(prompt)
                        .build())
                .build()));
        return client.messages().batches().create(batch.build());
    }

    public static MessageBatch await(AnthropicClient client, String batchId, Duration pollInterval, Duration maxWait)
            throws InterruptedException {
        var deadline = Instant.now().plus(maxWait);
        var batch = client.messages().batches().retrieve(batchId);
        while (!batch.processingStatus().equals(MessageBatch.ProcessingStatus.ENDED)) {
            if (Instant.now().isAfter(deadline)) {
                throw new IllegalStateException("Batch " + batchId + " has not ended after " + maxWait);
            }
            Thread.sleep(pollInterval);
            batch = client.messages().batches().retrieve(batchId);
        }
        return batch;
    }

    public static Map<String, String> results(AnthropicClient client, String batchId) {
        var results = new LinkedHashMap<String, String>();
        try (var response = client.messages().batches().resultsStreaming(batchId)) {
            // results come back in any order, so key them by custom id
            response.stream().forEach(item -> results.put(item.customId(), describe(item.result())));
        }
        return results;
    }

    private static String describe(MessageBatchResult result) {
        if (result.isSucceeded()) {
            return AnthropicSampleUtils.text(result.asSucceeded().message());
        }
        if (result.isErrored()) {
            return "errored: " + result.asErrored().error().error();
        }
        return result.isExpired() ? "expired" : "canceled";
    }

    static void main() throws InterruptedException {
        var client = AnthropicSampleUtils.clientFromEnv();
        var batch = submit(client, Map.of("jvm", "Define JVM.", "jdk", "Define JDK."));
        System.out.println("Submitted " + batch.id() + "; a batch can take up to 24 hours");
        await(client, batch.id(), Duration.ofSeconds(30), Duration.ofHours(1));
        results(client, batch.id()).forEach((id, text) -> System.out.println(id + ": " + text));
        client.close();
    }
}
