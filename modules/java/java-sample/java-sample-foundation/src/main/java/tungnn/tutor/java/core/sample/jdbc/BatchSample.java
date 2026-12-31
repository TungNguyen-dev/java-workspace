package tungnn.tutor.java.core.sample.jdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;

public class BatchSample {

    private final DataSource dataSource;

    static void main(String[] args) throws SQLException {
        DataSource dataSource = EmployeeDatabase.create("batch");
        BatchSample sample = new BatchSample(dataSource);

        sample.insertEmployeesBatch(List.of(employee(2001, "Kevin"), employee(2002, "Julia")));
        System.out.println("Employees after batch: " + countEmployees(dataSource));

        try {
            // The second row repeats a primary key, so the whole batch is rolled back
            sample.insertEmployeesBatch(List.of(employee(2003, "Irene"), employee(2001, "Kevin")));
        } catch (SQLException e) {
            System.out.println("Batch rejected: " + e.getMessage());
        }
        System.out.println("Employees after rollback: " + countEmployees(dataSource));
    }

    private static Map<String, Object> employee(int id, String firstName) {
        return Map.of(
                "EMPLOYEE_ID",
                id,
                "FIRST_NAME",
                firstName,
                "LAST_NAME",
                "Feeney",
                "EMAIL",
                "E" + id,
                "HIRE_DATE",
                LocalDate.of(2006, 5, 23),
                "JOB_ID",
                "ST_CLERK");
    }

    private static int countEmployees(DataSource dataSource) throws SQLException {
        try (Connection conn = dataSource.getConnection();
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM hr.employees")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    public BatchSample(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public void insertEmployeesBatch(List<Map<String, Object>> paramsList) throws SQLException {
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

            // Batch processing
            try (PreparedStatement pstmt = conn.prepareStatement(SQL)) {
                for (Map<String, Object> params : paramsList) {
                    pstmt.clearParameters();
                    pstmt.setObject(1, params.get("EMPLOYEE_ID"));
                    pstmt.setObject(2, params.get("FIRST_NAME"));
                    pstmt.setObject(3, params.get("LAST_NAME"));
                    pstmt.setObject(4, params.get("EMAIL"));
                    pstmt.setObject(5, params.get("HIRE_DATE"));
                    pstmt.setObject(6, params.get("JOB_ID"));
                    pstmt.addBatch();
                }

                pstmt.executeBatch();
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
