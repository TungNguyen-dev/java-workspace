package tungnn.tutor.java.foundation.jdbc;

import java.time.Duration;

public record QueryOptions(int fetchSize, Duration queryTimeout) {

    public static final QueryOptions DEFAULT = new QueryOptions(0, null);

    public QueryOptions {
        if (fetchSize < 0) {
            throw new IllegalArgumentException("fetchSize must not be negative: " + fetchSize);
        }
        if (queryTimeout != null) {
            if (queryTimeout.isNegative()) {
                throw new IllegalArgumentException("queryTimeout must not be negative: " + queryTimeout);
            }
            long seconds = queryTimeout.getSeconds();
            if (seconds > Integer.MAX_VALUE || (seconds == Integer.MAX_VALUE && queryTimeout.getNano() > 0)) {
                throw new IllegalArgumentException("queryTimeout is too large: " + queryTimeout);
            }
        }
    }

    public QueryOptions withFetchSize(int fetchSize) {
        return new QueryOptions(fetchSize, queryTimeout);
    }

    public QueryOptions withQueryTimeout(Duration queryTimeout) {
        return new QueryOptions(fetchSize, queryTimeout);
    }

    int queryTimeoutSeconds() {
        if (queryTimeout == null) {
            return 0;
        }
        // JDBC takes whole seconds and reads 0 as unlimited, so a sub-second timeout must round up
        return Math.toIntExact(queryTimeout.getSeconds() + (queryTimeout.getNano() > 0 ? 1 : 0));
    }
}
