package tungnn.tutor.java.ai.usage.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public record UsageSnapshot(
        String providerId,
        Instant fetchedAt,
        List<Balance> balances,
        List<TokenUsage> tokens,
        List<RequestCount> requests,
        List<CostLine> costs,
        List<String> warnings) {

    public UsageSnapshot {
        balances = List.copyOf(balances);
        tokens = List.copyOf(tokens);
        requests = List.copyOf(requests);
        costs = List.copyOf(costs);
        warnings = List.copyOf(warnings);
    }

    public static Builder builder(String providerId, Instant fetchedAt) {
        return new Builder(providerId, fetchedAt);
    }

    public static final class Builder {
        private final String providerId;
        private final Instant fetchedAt;
        private final List<Balance> balances = new ArrayList<>();
        private final List<TokenUsage> tokens = new ArrayList<>();
        private final List<RequestCount> requests = new ArrayList<>();
        private final List<CostLine> costs = new ArrayList<>();
        private final List<String> warnings = new ArrayList<>();

        private Builder(String providerId, Instant fetchedAt) {
            this.providerId = providerId;
            this.fetchedAt = fetchedAt;
        }

        public Builder balance(Balance balance) {
            balances.add(balance);
            return this;
        }

        public Builder tokens(TokenUsage usage) {
            tokens.add(usage);
            return this;
        }

        public Builder requests(RequestCount count) {
            requests.add(count);
            return this;
        }

        public Builder cost(CostLine line) {
            costs.add(line);
            return this;
        }

        public Builder warning(String warning) {
            warnings.add(warning);
            return this;
        }

        public UsageSnapshot build() {
            return new UsageSnapshot(providerId, fetchedAt, balances, tokens, requests, costs, warnings);
        }
    }
}
