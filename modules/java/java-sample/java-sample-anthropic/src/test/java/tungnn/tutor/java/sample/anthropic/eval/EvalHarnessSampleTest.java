package tungnn.tutor.java.sample.anthropic.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.sample.anthropic.eval.EvalHarnessSample.Case;
import tungnn.tutor.java.sample.anthropic.eval.EvalHarnessSample.CaseResult;
import tungnn.tutor.java.sample.anthropic.eval.EvalHarnessSample.Outcome;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;

class EvalHarnessSampleTest {

    private static final Case CASE =
            new Case("http-404", "What is 404?", List.of("not found"), 30, "Explains a missing resource.");

    @Test
    void loadsTheBundledDataset() {
        assertThat(EvalHarnessSample.loadDataset())
                .hasSizeGreaterThan(1)
                .extracting(Case::id)
                .doesNotHaveDuplicates();
    }

    @Test
    void codeGradeChecksPhrasesAndLength() {
        assertThat(EvalHarnessSample.codeGrade(CASE, "Not Found")).isEmpty();
        assertThat(EvalHarnessSample.codeGrade(CASE, "Gone")).containsExactly("missing 'not found'");
        assertThat(EvalHarnessSample.codeGrade(CASE, "not found " + "very ".repeat(30)))
                .containsExactly("expected 1 to 30 words, got 32");
    }

    @Test
    void passesWhenCodeGradeAndJudgeAgree() {
        var responses = new ArrayDeque<>(List.of("answer", "verdict-pass", "answer", "verdict-fail"));
        try (var stub = StubServer.start(request -> reply(responses.pop()))) {
            var report = EvalHarnessSample.run(
                    AnthropicTestUtils.client(stub.baseUrl()), EvalHarnessSample.TARGET_MODEL, List.of(CASE, CASE));

            assertThat(report.results())
                    .extracting(CaseResult::outcome)
                    .containsExactly(Outcome.PASSED, Outcome.FAILED_JUDGE);
            assertThat(report.passRate()).isEqualTo(0.5);
            var target = AnthropicTestUtils.body(stub.requests().get(0));
            var judge = AnthropicTestUtils.body(stub.requests().get(1));
            assertThat(target.path("model").asText()).isEqualTo(EvalHarnessSample.TARGET_MODEL);
            assertThat(judge.path("model").asText()).isEqualTo(AnthropicSampleUtils.DEFAULT_MODEL);
            assertThat(judge.at("/output_config/format/schema/required").toString())
                    .isEqualTo("[\"reasoning\",\"pass\"]");
            assertThat(judge.at("/messages/0/content").asText())
                    .contains("<rubric>" + CASE.rubric() + "</rubric>", "HTTP 404 means Not Found");
        }
    }

    @Test
    void skipsTheJudgeWhenTheCodeGradeFails() {
        try (var stub = StubServer.start(request -> reply("tool-answer"))) {
            assertThat(outcomes(stub)).containsExactly(Outcome.FAILED_CODE_GRADE);
            assertThat(stub.requests()).hasSize(1);
        }
    }

    @Test
    void reportsIncompleteAnswersJudgeErrorsAndApiErrors() {
        try (var stub = StubServer.start(request -> reply("truncated"))) {
            assertThat(outcomes(stub)).containsExactly(Outcome.INCOMPLETE);
        }
        var responses = new ArrayDeque<>(Arrays.asList("answer", "truncated", "answer", "tool-answer"));
        try (var stub = StubServer.start(request -> reply(responses.pop()))) {
            assertThat(outcomes(stub)).containsExactly(Outcome.JUDGE_ERROR);
            assertThat(outcomes(stub)).containsExactly(Outcome.JUDGE_ERROR);
        }
        try (var stub = StubServer.start(request -> new StubServer.Reply(400, FixtureUtils.read("eval/error.json")))) {
            assertThat(outcomes(stub)).containsExactly(Outcome.API_ERROR);
        }
    }

    private static List<Outcome> outcomes(StubServer stub) {
        return EvalHarnessSample.run(
                        AnthropicTestUtils.client(stub.baseUrl()), EvalHarnessSample.TARGET_MODEL, List.of(CASE))
                .results()
                .stream()
                .map(CaseResult::outcome)
                .toList();
    }

    private static StubServer.Reply reply(String fixture) {
        return StubServer.Reply.ok(FixtureUtils.read("eval/" + fixture + ".json"));
    }
}
