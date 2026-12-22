package tungnn.tutor.java.foundation.jdbc;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class JdbcUtils {

    private JdbcUtils() {}

    public static Connection getConnection(String url, String username, String password) {
        try {
            return DriverManager.getConnection(url, username, password);
        } catch (SQLException e) {
            throw new RuntimeException("Database connection error: " + e.getMessage(), e);
        }
    }

    public static ResultSet executeQuery(Connection conn, String sql) {
        try {
            Statement stmt = conn.createStatement();
            return stmt.executeQuery(sql);
        } catch (SQLException e) {
            throw new RuntimeException("Query execution error: " + e.getMessage(), e);
        }
    }

    public static int executeDMLQuery(Connection conn, String sql, JdbcParameters parameters) {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            setParameters(stmt, parameters);
            return stmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("DML query execution error: " + e.getMessage(), e);
        }
    }

    public static int[] executeBulkDMLQuery(Connection conn, String sql, List<JdbcParameters> batchParameters) {

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            if (batchParameters != null) {
                for (JdbcParameters parameters : batchParameters) {
                    setParameters(stmt, parameters);
                    stmt.addBatch(); // Add to the batch
                }
            }
            return stmt.executeBatch(); // Execute the whole batch
        } catch (SQLException e) {
            throw new RuntimeException("Bulk DML query execution error: " + e.getMessage(), e);
        }
    }

    private static void setParameters(PreparedStatement stmt, JdbcParameters parameters) throws SQLException {
        if (parameters == null || parameters.parameters() == null) {
            return;
        }

        // Copy into an ArrayList before sorting to avoid UnsupportedOperationException if the list is
        // Immutable
        List<JdbcParameters.Parameter> params = new ArrayList<>(parameters.parameters());
        params.sort(Comparator.comparing(JdbcParameters.Parameter::pos));

        for (var param : params) {
            if (param.type() != null) {
                stmt.setObject(param.pos(), param.value(), param.type());
            } else {
                stmt.setObject(param.pos(), param.value());
            }
        }
    }
}
