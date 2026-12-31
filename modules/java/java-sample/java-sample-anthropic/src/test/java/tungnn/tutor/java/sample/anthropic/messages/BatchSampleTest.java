package tungnn.tutor.java.sample.anthropic.messages;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;

class BatchSampleTest {

    @Test
    void submitsOneRequestPerCustomId() {
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(FixtureUtils.read("batch-in-progress.json")))) {
            var prompts = new LinkedHashMap<String, String>();
            prompts.put("jvm", "Define JVM.");
            prompts.put("jdk", "Define JDK.");

            var batch = BatchSample.submit(AnthropicTestUtils.client(stub.baseUrl()), prompts);

            assertThat(batch.id()).isEqualTo("msgbatch_01");
            var request = stub.requests().getFirst();
            assertThat(request.path()).isEqualTo("/v1/messages/batches");
            var requests = AnthropicTestUtils.body(request).path("requests");
            assertThat(requests).hasSize(2);
            assertThat(requests.path(0).path("custom_id").asText()).isEqualTo("jvm");
            assertThat(requests.path(1)
                            .path("params")
                            .path("messages")
                            .path(0)
                            .path("content")
                            .asText())
                    .isEqualTo("Define JDK.");
        }
    }

    @Test
    void pollsUntilTheBatchEnds() throws InterruptedException {
        var calls = new AtomicInteger();
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(
                FixtureUtils.read(calls.getAndIncrement() == 0 ? "batch-in-progress.json" : "batch-ended.json")))) {
            var batch = BatchSample.await(
                    AnthropicTestUtils.client(stub.baseUrl()),
                    "msgbatch_01",
                    Duration.ofMillis(1),
                    Duration.ofSeconds(30));

            assertThat(batch.requestCounts().succeeded()).isEqualTo(1);
            assertThat(stub.requests())
                    .hasSize(2)
                    .allMatch(request -> request.path().equals("/v1/messages/batches/msgbatch_01"));
        }
    }

    @Test
    void keysResultsByCustomId() {
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(
                FixtureUtils.read(request.path().endsWith("/results") ? "batch-results.jsonl" : "batch-ended.json")))) {
            var results = BatchSample.results(AnthropicTestUtils.client(stub.baseUrl()), "msgbatch_01");

            assertThat(results).containsEntry("jvm", "Java Virtual Machine");
            assertThat(results.get("jdk")).startsWith("errored:").contains("Bad request");
            assertThat(stub.requests().getLast().path()).isEqualTo("/v1/messages/batches/msgbatch_01/results");
        }
    }
}
