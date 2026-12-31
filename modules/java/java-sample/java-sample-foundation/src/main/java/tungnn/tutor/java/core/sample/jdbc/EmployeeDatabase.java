package tungnn.tutor.java.core.sample.jdbc;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;

final class EmployeeDatabase {

    private EmployeeDatabase() {}

    static String url(String name) {
        // DB_CLOSE_DELAY=-1 keeps the in-memory database after the last connection closes
        return "jdbc:h2:mem:" + name + ";DB_CLOSE_DELAY=-1";
    }

    static DataSource create(String name) throws SQLException {
        DataSource dataSource = ConnectionSample.createDataSource(url(name), "sa", "");
        try (Connection conn = dataSource.getConnection()) {
            createTables(conn);
        }
        return dataSource;
    }

    static void createTables(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE SCHEMA hr");
            stmt.execute("""
                CREATE TABLE hr.departments (
                    department_id INT PRIMARY KEY,
                    department_name VARCHAR(30) NOT NULL
                )
                """);
            stmt.execute("""
                CREATE TABLE hr.employees (
                    employee_id INT PRIMARY KEY,
                    first_name VARCHAR(20),
                    last_name VARCHAR(25) NOT NULL,
                    email VARCHAR(25) NOT NULL,
                    hire_date DATE NOT NULL,
                    job_id VARCHAR(10) NOT NULL,
                    department_id INT REFERENCES hr.departments
                )
                """);
            stmt.execute("INSERT INTO hr.departments VALUES (10, 'Administration'), (50, 'Shipping')");
            stmt.execute("""
                INSERT INTO hr.employees VALUES
                    (1001, 'Jennifer', 'Whalen', 'JWHALEN', DATE '2003-09-17', 'AD_ASST', 10),
                    (1002, 'Adam', 'Fripp', 'AFRIPP', DATE '2005-04-10', 'ST_MAN', 50),
                    (1003, 'Payam', 'Kaufling', 'PKAUFLIN', DATE '2003-05-01', 'ST_MAN', 50)
                """);
        }
    }
}
