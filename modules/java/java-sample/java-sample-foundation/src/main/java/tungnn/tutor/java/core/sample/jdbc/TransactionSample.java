package tungnn.tutor.java.core.sample.jdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;

public class TransactionSample {

    private final DataSource dataSource;

    public TransactionSample(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    static void main(String[] args) throws SQLException {
        DataSource dataSource = EmployeeDatabase.create("transaction");
        TransactionSample sample = new TransactionSample(dataSource);

        sample.insertEmployeeWithTransaction(employee(3001, "Laura"), employee(3002, "Mozhe"));
        printEmployees(dataSource);

        try {
            sample.insertEmployeeWithTransaction(employee(3001, "Laura"), employee(3003, "James"));
        } catch (SQLException e) {
            System.out.println("Transaction rolled back: " + e.getMessage());
        }
        printEmployees(dataSource);
    }

    private static Map<String, Object> employee(int id, String firstName) {
        return Map.of(
                "EMPLOYEE_ID",
                id,
                "FIRST_NAME",
                firstName,
                "LAST_NAME",
                "Bissot",
                "EMAIL",
                "E" + id,
                "HIRE_DATE",
                LocalDate.of(2005, 8, 20),
                "JOB_ID",
                "ST_CLERK");
    }

    private static void printEmployees(DataSource dataSource) throws SQLException {
        try (Connection conn = dataSource.getConnection();
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery("SELECT employee_id FROM hr.employees ORDER BY employee_id")) {
            List<Integer> ids = new ArrayList<>();
            while (rs.next()) {
                ids.add(rs.getInt(1));
            }
            System.out.println("Employee ids: " + ids);
        }
    }

    public void insertEmployeeWithTransaction(Map<String, Object> params, Map<String, Object> afterSavepoint)
            throws SQLException {
        final String SQL = """
            INSERT INTO hr.EMPLOYEES (
                EMPLOYEE_ID,
                FIRST_NAME,
                LAST_NAME,
                EMAIL,
                HIRE_DATE,
                JOB_ID
            ) VALUES (?, ?, ?, ?, ?, ?)
            """;
        Connection conn = null;

        try {
            conn = dataSource.getConnection();
            conn.setAutoCommit(false);

            try (PreparedStatement pstmt = conn.prepareStatement(SQL)) {
                pstmt.clearParameters();
                pstmt.setObject(1, params.get("EMPLOYEE_ID"));
                pstmt.setObject(2, params.get("FIRST_NAME"));
                pstmt.setObject(3, params.get("LAST_NAME"));
                pstmt.setObject(4, params.get("EMAIL"));
                pstmt.setObject(5, params.get("HIRE_DATE"));
                pstmt.setObject(6, params.get("JOB_ID"));
                pstmt.executeUpdate();

                Savepoint savepoint = conn.setSavepoint("AfterFirstInsert");

                pstmt.clearParameters();
                pstmt.setObject(1, afterSavepoint.get("EMPLOYEE_ID"));
                pstmt.setObject(2, afterSavepoint.get("FIRST_NAME"));
                pstmt.setObject(3, afterSavepoint.get("LAST_NAME"));
                pstmt.setObject(4, afterSavepoint.get("EMAIL"));
                pstmt.setObject(5, afterSavepoint.get("HIRE_DATE"));
                pstmt.setObject(6, afterSavepoint.get("JOB_ID"));
                pstmt.executeUpdate();

                // Undoes only the second insert; the first one is still committed below
                conn.rollback(savepoint);
            }

            conn.commit();
        } catch (SQLException e) {
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    e.addSuppressed(rollbackEx);
                }
            }
            throw e;
        } finally {
            if (conn != null) {
                conn.close();
            }
        }
    }
}
