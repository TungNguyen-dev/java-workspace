package tungnn.tutor.java.tool.aiusage;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.usage.ProviderResult;
import tungnn.tutor.java.ai.usage.ProviderResult.Status;
import tungnn.tutor.java.ai.usage.UsageReport;
import tungnn.tutor.java.ai.usage.model.Balance;
import tungnn.tutor.java.ai.usage.model.CostLine;
import tungnn.tutor.java.ai.usage.model.Money;
import tungnn.tutor.java.ai.usage.model.TokenUsage;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.model.UsageSnapshot;

class UsageRowUtilsTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T00:00:00Z"), ZoneOffset.UTC);

    private static UsageReport report() {
        var snapshot = UsageSnapshot.builder("anthropic", CLOCK.instant())
                .tokens(new TokenUsage("m1", LocalDate.of(2026, 12, 1), 10, 0, 0, 5))
                .cost(new CostLine("tokens", LocalDate.of(2026, 12, 1), new Money(new BigDecimal("0.0010"), "USD")))
                .cost(new CostLine("tokens", LocalDate.of(2026, 12, 2), new Money(new BigDecimal("1.5"), "USD")))
                .warning("partial")
                .build();
        var balance = UsageSnapshot.builder("deepseek", CLOCK.instant())
                .balance(new Balance("CNY", Money.of("110.00", "CNY"), Money.of("10.00", "CNY"), null, true))
                .build();
        return new UsageReport(
                UsageQuery.lastDays(7, CLOCK),
                List.of(
                        new ProviderResult("anthropic", Status.OK, snapshot, null, Duration.ZERO),
                        new ProviderResult("deepseek", Status.OK, balance, null, Duration.ZERO),
                        new ProviderResult("gemini", Status.NOT_CONFIGURED, null, "set project", Duration.ZERO)));
    }

    @Test
    void shouldFlattenEverySectionIntoRowsWithFixedColumns() {
        var rows = UsageRowUtils.toRows(report());

        assertThat(rows).allSatisfy(row -> assertThat(row.keySet()).containsExactlyElementsOf(UsageRowUtils.COLUMNS));
        assertThat(rows)
                .extracting(r -> r.get("Kind"))
                .containsExactly(
                        "TOKENS_INPUT",
                        "TOKENS_OUTPUT",
                        "COST",
                        "COST",
                        "WARNING",
                        "BALANCE",
                        "BALANCE",
                        "BALANCE",
                        "");
        assertThat(rows.getLast().get("Status")).isEqualTo("NOT_CONFIGURED");
        assertThat(rows.getLast().get("Note")).isEqualTo("set project");
    }

    @Test
    void shouldRenderMoneyWithoutScientificNotation() {
        var rows = UsageRowUtils.toRows(report());

        assertThat(rows.get(2).get("Value")).isEqualTo("0.0010");
    }

    @Test
    void shouldSummarizeStatusesAndCostTotalsPerCurrency() {
        assertThat(UsageRowUtils.summary(report()))
                .isEqualTo("anthropic: OK; deepseek: OK; gemini: NOT_CONFIGURED; cost USD 1.5010");
    }
}
