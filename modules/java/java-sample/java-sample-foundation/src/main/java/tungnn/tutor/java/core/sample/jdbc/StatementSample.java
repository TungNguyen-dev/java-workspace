package tungnn.tutor.java.core.sample.jdbc;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Map;
import javax.sql.DataSource;

public class StatementSample {

    private static DataSource dataSource;

    static void main(String[] args) throws SQLException {
        dataSource = EmployeeDatabase.create("statement");
        createProcedure();

        System.out.println("--- Statement ---");
        statement();
        System.out.println("--- PreparedStatement ---");
        preparedStatement();
        System.out.println("--- CallableStatement ---");
        callableStatement();
        System.out.println("--- Open ResultSet ---");
        openResultSet();

        System.out.println("--- DML ---");
        Map<String, Object> params = Map.of(
                "EMPLOYEE_ID", 1004,
                "FIRST_NAME", "Shanta",
                "LAST_NAME", "Vollman",
                "EMAIL", "SVOLLMAN",
                "HIRE_DATE", LocalDate.of(2005, 10, 10),
                "JOB_ID", "ST_MAN");
        System.out.println("Inserted rows: " + insertEmployee(params));
        System.out.println("Updated rows: " + updateEmployeeEmail(Map.of("EMPLOYEE_ID", 1004, "EMAIL", "SVOLL")));
        System.out.println("Deleted rows: " + deleteEmployee(Map.of("EMPLOYEE_ID", 1004)));
    }

    // H2 has no stored procedure language: an alias exposes a public static Java method as one
    private static void createProcedure() throws SQLException {
        try (Connection conn = dataSource.getConnection();
                Statement stmt = conn.createStatement()) {
            stmt.execute(
                    "CREATE ALIAS get_employee_by_id FOR '" + StatementSample.class.getName() + ".getEmployeeById'");
        }
    }

    // H2 passes the calling connection as the first argument
    public static ResultSet getEmployeeById(Connection conn, int employeeId) throws SQLException {
        PreparedStatement stmt = conn.prepareStatement("SELECT * FROM hr.employees WHERE employee_id = ?");
        stmt.setInt(1, employeeId);
        return stmt.executeQuery();
    }

    public static void statement() {
        String sql = "SELECT * FROM hr.departments";
        try (Connection conn = dataSource.getConnection();
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                System.out.println(rs.getInt("department_id") + " - " + rs.getString("department_name"));
            }

        } catch (SQLException e) {
            throw new RuntimeException("Error executing Statement", e);
        }
    }

    public static void preparedStatement() {
        String sql = "SELECT * FROM hr.employees WHERE department_id = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, 50);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    System.out.println(rs.getString("first_name") + " " + rs.getString("last_name"));
                }
            }

        } catch (SQLException e) {
            throw new RuntimeException("Error executing PreparedStatement", e);
        }
    }

    public static void callableStatement() {
        String sql = "{ call get_employee_by_id(?) }";
        try (Connection conn = dataSource.getConnection();
                CallableStatement stmt = conn.prepareCall(sql)) {

            stmt.setInt(1, 1001);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    System.out.println(rs.getString("first_name"));
                }
            }

        } catch (SQLException e) {
            throw new RuntimeException("Error executing CallableStatement", e);
        }
    }

    public static void openResultSet() {
        try (Connection conn = dataSource.getConnection()) {
            Statement statement;
            try (ResultSet rs = executeQuery(conn, "SELECT * FROM hr.departments")) {
                statement = rs.getStatement();
                while (rs.next()) {
                    System.out.println(rs.getString("department_name"));
                }
            }
            System.out.println("Statement closed with its ResultSet: " + statement.isClosed());

        } catch (SQLException e) {
            throw new RuntimeException("Error reading an open ResultSet", e);
        }
    }

    private static ResultSet executeQuery(Connection conn, String sql) throws SQLException {
        Statement stmt = conn.createStatement();
        try {
            // The caller owns the ResultSet; closeOnCompletion releases the statement when it is closed
            stmt.closeOnCompletion();
            return stmt.executeQuery(sql);
        } catch (SQLException e) {
            stmt.close();
            throw e;
        }
    }

    private static int insertEmployee(Map<String, Object> params) throws SQLException {
        String sql = """
            INSERT INTO hr.EMPLOYEES (
                EMPLOYEE_ID,
                FIRST_NAME,
                LAST_NAME,
                EMAIL,
                HIRE_DATE,
                JOB_ID
            ) VALUES (?, ?, ?, ?, ?, ?)
            """;

        try (Connection conn = dataSource.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setObject(1, params.get("EMPLOYEE_ID"));
            pstmt.setObject(2, params.get("FIRST_NAME"));
            pstmt.setObject(3, params.get("LAST_NAME"));
            pstmt.setObject(4, params.get("EMAIL"));
            pstmt.setObject(5, params.get("HIRE_DATE"));
            pstmt.setObject(6, params.get("JOB_ID"));

            return pstmt.executeUpdate();
        }
    }

    private static int updateEmployeeEmail(Map<String, Object> params) throws SQLException {
        String sql = """
            UPDATE hr.EMPLOYEES
            SET EMAIL = ?
            WHERE EMPLOYEE_ID = ?
            """;

        try (Connection conn = dataSource.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setObject(1, params.get("EMAIL"));
            pstmt.setObject(2, params.get("EMPLOYEE_ID"));

            return pstmt.executeUpdate();
        }
    }

    private static int deleteEmployee(Map<String, Object> params) throws SQLException {
        String sql = """
            DELETE FROM hr.EMPLOYEES
            WHERE EMPLOYEE_ID = ?
            """;

        try (Connection conn = dataSource.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setObject(1, params.get("EMPLOYEE_ID"));

            return pstmt.executeUpdate();
        }
    }
}
