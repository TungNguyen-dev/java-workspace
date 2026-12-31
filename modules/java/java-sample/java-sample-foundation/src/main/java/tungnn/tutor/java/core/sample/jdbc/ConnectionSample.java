package tungnn.tutor.java.core.sample.jdbc;

import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.Statement;
import java.util.logging.Logger;
import javax.sql.DataSource;

public class ConnectionSample {

    private static final String SQL = "SELECT * FROM hr.employees";

    static void main(String[] args) throws SQLException {
        String url = EmployeeDatabase.url("connection");
        try (Connection conn = DriverManager.getConnection(url, "sa", "")) {
            EmployeeDatabase.createTables(conn);
        }

        usingDriverManager(url, "sa", "");
        usingDataSource(createDataSource(url, "sa", ""));
    }

    private static void usingDriverManager(String url, String user, String password) throws SQLException {
        try (Connection conn = DriverManager.getConnection(url, user, password);
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery(SQL)) {

            System.out.println("Connected to database");
            while (rs.next()) {
                Integer employeeId = rs.getInt("employee_id");
                String fullName = rs.getString("first_name") + " " + rs.getString("last_name");
                System.out.println(employeeId + " - " + fullName);
            }
        }
    }

    private static void usingDataSource(DataSource dataSource) throws SQLException {
        try (Connection conn = dataSource.getConnection();
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery(SQL)) {

            System.out.println("Connected to database");
            while (rs.next()) {
                Integer employeeId = rs.getInt("employee_id");
                String fullName = rs.getString("first_name") + " " + rs.getString("last_name");
                System.out.println(employeeId + " - " + fullName);
            }
        }
    }

    static DataSource createDataSource(String url, String user, String password) {
        return new DriverManagerDataSource(url, user, password);
    }

    private record DriverManagerDataSource(String url, String user, String password) implements DataSource {

        @Override
        public Connection getConnection() throws SQLException {
            return DriverManager.getConnection(url, user, password);
        }

        @Override
        public Connection getConnection(String username, String pass) throws SQLException {
            return DriverManager.getConnection(url, username, pass);
        }

        @Override
        public PrintWriter getLogWriter() {
            return null;
        }

        @Override
        public void setLogWriter(PrintWriter out) {}

        @Override
        public int getLoginTimeout() {
            return DriverManager.getLoginTimeout();
        }

        @Override
        public void setLoginTimeout(int seconds) {
            DriverManager.setLoginTimeout(seconds);
        }

        @Override
        public Logger getParentLogger() throws SQLFeatureNotSupportedException {
            throw new SQLFeatureNotSupportedException();
        }

        @Override
        public <T> T unwrap(Class<T> iface) throws SQLException {
            throw new SQLException("Not a wrapper for " + iface);
        }

        @Override
        public boolean isWrapperFor(Class<?> iface) {
            return false;
        }
    }
}
