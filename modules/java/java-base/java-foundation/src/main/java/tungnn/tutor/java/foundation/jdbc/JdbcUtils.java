package tungnn.tutor.java.foundation.jdbc;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class JdbcUtils {

    private static final int MAX_SQL_IN_MESSAGE = 200;

    private JdbcUtils() {}

    public static Connection getConnection(String url, String username, String password) {
        Objects.requireNonNull(url, "url must not be null");
        try {
            return DriverManager.getConnection(url, username, password);
        } catch (SQLException e) {
            throw new JdbcException("Database connection error: " + e.getMessage(), e);
        }
    }

    public static ResultSet executeQuery(Connection conn, String sql) {
        Objects.requireNonNull(conn, "conn must not be null");
        Objects.requireNonNull(sql, "sql must not be null");

        try {
            Statement stmt = conn.createStatement();
            try {
                // The caller owns the ResultSet; closeOnCompletion releases the statement when it is closed
                stmt.closeOnCompletion();
                return stmt.executeQuery(sql);
            } catch (SQLException e) {
                stmt.close();
                throw e;
            }
        } catch (SQLException e) {
            throw failure("Query execution error", sql, e);
        }
    }

    public static <T> List<T> query(Connection conn, String sql, JdbcParameters parameters, RowMapper<T> mapper) {
        Objects.requireNonNull(conn, "conn must not be null");
        Objects.requireNonNull(sql, "sql must not be null");
        Objects.requireNonNull(mapper, "mapper must not be null");

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            setParameters(stmt, parameters);
            try (var rs = stmt.executeQuery()) {
                var rows = new ArrayList<T>();
                while (rs.next()) {
                    rows.add(mapper.map(rs));
                }
                return rows;
            }
        } catch (SQLException e) {
            throw failure("Query execution error", sql, e);
        }
    }

    public static int executeDMLQuery(Connection conn, String sql, JdbcParameters parameters) {
        return executeUpdate(conn, sql, parameters);
    }

    public static int executeUpdate(Connection conn, String sql, JdbcParameters parameters) {
        Objects.requireNonNull(conn, "conn must not be null");
        Objects.requireNonNull(sql, "sql must not be null");

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            setParameters(stmt, parameters);
            return stmt.executeUpdate();
        } catch (SQLException e) {
            throw failure("Update execution error", sql, e);
        }
    }

    public static int[] executeBulkDMLQuery(Connection conn, String sql, List<JdbcParameters> batchParameters) {
        return executeBatch(conn, sql, batchParameters == null ? List.of() : batchParameters);
    }

    public static int[] executeBatch(Connection conn, String sql, List<JdbcParameters> batchParameters) {
        Objects.requireNonNull(conn, "conn must not be null");
        Objects.requireNonNull(sql, "sql must not be null");
        Objects.requireNonNull(batchParameters, "batchParameters must not be null");

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            for (JdbcParameters parameters : batchParameters) {
                setParameters(stmt, parameters);
                stmt.addBatch();
            }
            return stmt.executeBatch();
        } catch (SQLException e) {
            throw failure("Batch execution error", sql, e);
        }
    }

    private static void setParameters(PreparedStatement stmt, JdbcParameters parameters) throws SQLException {
        if (parameters == null) {
            return;
        }
        for (var param : parameters.parameters()) {
            if (param.type() != null) {
                stmt.setObject(param.pos(), param.value(), param.type());
            } else {
                stmt.setObject(param.pos(), param.value());
            }
        }
    }

    private static JdbcException failure(String what, String sql, SQLException e) {
        var shown = sql.length() > MAX_SQL_IN_MESSAGE ? sql.substring(0, MAX_SQL_IN_MESSAGE) + "..." : sql;
        return new JdbcException(what + ": " + e.getMessage() + " [sql=" + shown + "]", e);
    }
}
