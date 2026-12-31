package tungnn.tutor.java.foundation.jdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLType;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import javax.sql.DataSource;

public final class JdbcUtils {

    private static final int MAX_SQL_IN_MESSAGE = 200;
    private static final String QUERY_ERROR = "Query execution error";
    private static final String TRANSACTION_ERROR = "Transaction failed";

    private JdbcUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static <T> List<T> query(Connection conn, String sql, JdbcParameters parameters, RowMapper<T> mapper) {
        return query(conn, sql, parameters, mapper, QueryOptions.DEFAULT);
    }

    public static <T> List<T> query(
            Connection conn, String sql, JdbcParameters parameters, RowMapper<T> mapper, QueryOptions options) {
        Objects.requireNonNull(conn, "conn must not be null");
        Objects.requireNonNull(sql, "sql must not be null");
        Objects.requireNonNull(mapper, "mapper must not be null");
        Objects.requireNonNull(options, "options must not be null");

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            apply(stmt, options);
            bind(stmt, parameters);
            try (var rs = stmt.executeQuery()) {
                return mapAll(rs, mapper);
            }
        } catch (SQLException e) {
            throw failure(QUERY_ERROR, sql, e);
        }
    }

    public static <T> Optional<T> queryOne(
            Connection conn, String sql, JdbcParameters parameters, RowMapper<T> mapper) {
        Objects.requireNonNull(conn, "conn must not be null");
        Objects.requireNonNull(sql, "sql must not be null");
        Objects.requireNonNull(mapper, "mapper must not be null");

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            // Two rows are enough to detect a non-unique result without fetching the rest
            stmt.setMaxRows(2);
            bind(stmt, parameters);
            try (var rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                var row = mapper.map(rs);
                if (rs.next()) {
                    throw new JdbcException("Expected at most one row but got more" + sqlSuffix(sql));
                }
                return Optional.ofNullable(row);
            }
        } catch (SQLException e) {
            throw failure(QUERY_ERROR, sql, e);
        }
    }

    public static <T> Optional<T> queryValue(Connection conn, String sql, JdbcParameters parameters, Class<T> type) {
        Objects.requireNonNull(type, "type must not be null");
        return queryOne(conn, sql, parameters, rs -> rs.getObject(1, type));
    }

    public static <T> Stream<T> stream(Connection conn, String sql, JdbcParameters parameters, RowMapper<T> mapper) {
        return stream(conn, sql, parameters, mapper, QueryOptions.DEFAULT);
    }

    public static <T> Stream<T> stream(
            Connection conn, String sql, JdbcParameters parameters, RowMapper<T> mapper, QueryOptions options) {
        Objects.requireNonNull(conn, "conn must not be null");
        Objects.requireNonNull(sql, "sql must not be null");
        Objects.requireNonNull(mapper, "mapper must not be null");
        Objects.requireNonNull(options, "options must not be null");

        PreparedStatement stmt = null;
        try {
            stmt = conn.prepareStatement(sql, ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY);
            apply(stmt, options);
            bind(stmt, parameters);
            var rows = new RowSpliterator<>(stmt, stmt.executeQuery(), mapper, sql);
            return StreamSupport.stream(rows, false).onClose(rows::close);
        } catch (SQLException e) {
            var failure = failure(QUERY_ERROR, sql, e);
            close(stmt, failure);
            throw failure;
        } catch (RuntimeException | Error e) {
            close(stmt, e);
            throw e;
        }
    }

    public static int executeUpdate(Connection conn, String sql, JdbcParameters parameters) {
        Objects.requireNonNull(conn, "conn must not be null");
        Objects.requireNonNull(sql, "sql must not be null");

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            bind(stmt, parameters);
            return stmt.executeUpdate();
        } catch (SQLException e) {
            throw failure("Update execution error", sql, e);
        }
    }

    public static int[] executeBatch(Connection conn, String sql, List<JdbcParameters> batchParameters) {
        Objects.requireNonNull(conn, "conn must not be null");
        Objects.requireNonNull(sql, "sql must not be null");
        Objects.requireNonNull(batchParameters, "batchParameters must not be null");
        if (batchParameters.isEmpty()) {
            return new int[0];
        }

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            for (JdbcParameters parameters : batchParameters) {
                bind(stmt, parameters);
                stmt.addBatch();
            }
            return stmt.executeBatch();
        } catch (SQLException e) {
            throw failure("Batch execution error", sql, e);
        }
    }

    public static <K> List<K> insertReturningKeys(
            Connection conn, String sql, JdbcParameters parameters, RowMapper<K> keyMapper, String... keyColumns) {
        Objects.requireNonNull(conn, "conn must not be null");
        Objects.requireNonNull(sql, "sql must not be null");
        Objects.requireNonNull(keyMapper, "keyMapper must not be null");
        Objects.requireNonNull(keyColumns, "keyColumns must not be null");

        try (PreparedStatement stmt = keyColumns.length == 0
                ? conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)
                : conn.prepareStatement(sql, keyColumns)) {
            bind(stmt, parameters);
            stmt.executeUpdate();
            try (var keys = stmt.getGeneratedKeys()) {
                return mapAll(keys, keyMapper);
            }
        } catch (SQLException e) {
            throw failure("Insert execution error", sql, e);
        }
    }

    public static <T> T withConnection(DataSource dataSource, ConnectionCallback<T> work) {
        Objects.requireNonNull(dataSource, "dataSource must not be null");
        Objects.requireNonNull(work, "work must not be null");

        try (var conn = dataSource.getConnection()) {
            return work.apply(conn);
        } catch (SQLException e) {
            throw failure("Connection error", null, e);
        }
    }

    public static <T> T inTransaction(DataSource dataSource, ConnectionCallback<T> work) {
        Objects.requireNonNull(work, "work must not be null");
        return withConnection(dataSource, conn -> inTransaction(conn, work));
    }

    public static <T> T inTransaction(Connection conn, ConnectionCallback<T> work) {
        Objects.requireNonNull(conn, "conn must not be null");
        Objects.requireNonNull(work, "work must not be null");

        boolean owner;
        try {
            owner = conn.getAutoCommit();
            if (owner) {
                conn.setAutoCommit(false);
            }
        } catch (SQLException e) {
            throw failure(TRANSACTION_ERROR, null, e);
        }

        // Auto-commit already off means the caller owns the transaction, including its outcome
        if (!owner) {
            try {
                return work.apply(conn);
            } catch (SQLException e) {
                throw failure(TRANSACTION_ERROR, null, e);
            }
        }

        Throwable primary = null;
        boolean restore = true;
        try {
            var result = work.apply(conn);
            conn.commit();
            return result;
        } catch (SQLException e) {
            var failure = failure(TRANSACTION_ERROR, null, e);
            primary = failure;
            restore = rollback(conn, failure);
            throw failure;
        } catch (Throwable e) {
            primary = e;
            restore = rollback(conn, e);
            throw e;
        } finally {
            // Changing auto-commit would commit the work that could not be rolled back
            if (restore) {
                restoreAutoCommit(conn, primary);
            }
        }
    }

    private static boolean rollback(Connection conn, Throwable primary) {
        try {
            conn.rollback();
            return true;
        } catch (Throwable e) {
            primary.addSuppressed(e);
            return false;
        }
    }

    private static void restoreAutoCommit(Connection conn, Throwable primary) {
        try {
            conn.setAutoCommit(true);
        } catch (SQLException e) {
            if (primary == null) {
                throw failure("Cannot restore auto-commit", null, e);
            }
            primary.addSuppressed(e);
        }
    }

    private static void apply(PreparedStatement stmt, QueryOptions options) throws SQLException {
        if (options.fetchSize() > 0) {
            stmt.setFetchSize(options.fetchSize());
        }
        int timeout = options.queryTimeoutSeconds();
        if (timeout > 0) {
            stmt.setQueryTimeout(timeout);
        }
    }

    private static void bind(PreparedStatement stmt, JdbcParameters parameters) throws SQLException {
        if (parameters == null) {
            return;
        }
        int index = 1;
        for (var value : parameters.values()) {
            if (value instanceof JdbcParameters.Typed(var type, var typedValue)) {
                stmt.setObject(index, typedValue, type);
            } else {
                stmt.setObject(index, value);
            }
            index++;
        }
    }

    private static <T> List<T> mapAll(ResultSet rs, RowMapper<T> mapper) throws SQLException {
        var rows = new ArrayList<T>();
        while (rs.next()) {
            rows.add(mapper.map(rs));
        }
        return rows;
    }

    private static void close(AutoCloseable resource, Throwable primary) {
        if (resource == null) {
            return;
        }
        try {
            resource.close();
        } catch (Exception e) {
            primary.addSuppressed(e);
        }
    }

    private static JdbcException failure(String what, String sql, SQLException e) {
        var message = new StringBuilder(what)
                .append(": ")
                .append(e.getMessage())
                .append(" (SQLState ")
                .append(e.getSQLState())
                .append(", error code ")
                .append(e.getErrorCode())
                .append(')');
        var next = e.getNextException();
        if (next != null) {
            message.append("; next: ").append(next.getMessage());
        }
        if (sql != null) {
            message.append(sqlSuffix(sql));
        }
        return new JdbcException(message.toString(), e);
    }

    private static String sqlSuffix(String sql) {
        var shown = sql.length() > MAX_SQL_IN_MESSAGE ? sql.substring(0, MAX_SQL_IN_MESSAGE) + "..." : sql;
        return " [sql=" + shown + "]";
    }

    private static final class RowSpliterator<T> extends Spliterators.AbstractSpliterator<T> {

        private final PreparedStatement stmt;
        private final ResultSet rs;
        private final RowMapper<T> mapper;
        private final String sql;
        private boolean closed;

        private RowSpliterator(PreparedStatement stmt, ResultSet rs, RowMapper<T> mapper, String sql) {
            super(Long.MAX_VALUE, Spliterator.ORDERED);
            this.stmt = stmt;
            this.rs = rs;
            this.mapper = mapper;
            this.sql = sql;
        }

        @Override
        public boolean tryAdvance(Consumer<? super T> action) {
            if (closed) {
                return false;
            }
            try {
                if (rs.next()) {
                    action.accept(mapper.map(rs));
                    return true;
                }
            } catch (SQLException e) {
                var failure = failure(QUERY_ERROR, sql, e);
                closeAfter(failure);
                throw failure;
            } catch (RuntimeException | Error e) {
                closeAfter(e);
                throw e;
            }
            close();
            return false;
        }

        private void close() {
            if (closed) {
                return;
            }
            closed = true;
            // Closes the ResultSet first, then the Statement, keeping a second failure as suppressed
            try (stmt;
                    rs) {
            } catch (SQLException e) {
                throw failure("Result close error", sql, e);
            }
        }

        private void closeAfter(Throwable primary) {
            try {
                close();
            } catch (RuntimeException e) {
                primary.addSuppressed(e);
            }
        }
    }

    public record JdbcParameters(List<Object> values) {

        public JdbcParameters {
            // List.copyOf would reject null elements, and null values are legitimate parameters
            values = (values == null) ? List.of() : Collections.unmodifiableList(new ArrayList<>(values));
        }

        public static JdbcParameters of(Object... values) {
            return new JdbcParameters(values == null ? null : Arrays.asList(values));
        }

        public static JdbcParameters none() {
            return new JdbcParameters(null);
        }

        public static Typed typed(SQLType type, Object value) {
            return new Typed(type, value);
        }

        public record Typed(SQLType type, Object value) {

            public Typed {
                Objects.requireNonNull(type, "type must not be null");
            }
        }
    }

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
}
