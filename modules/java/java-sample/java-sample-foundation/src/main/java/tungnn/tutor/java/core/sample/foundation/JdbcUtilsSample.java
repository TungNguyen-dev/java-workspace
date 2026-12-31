package tungnn.tutor.java.core.sample.foundation;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.stream.Stream;
import tungnn.tutor.java.foundation.jdbc.JdbcException;
import tungnn.tutor.java.foundation.jdbc.JdbcUtils;
import tungnn.tutor.java.foundation.jdbc.JdbcUtils.JdbcParameters;
import tungnn.tutor.java.foundation.jdbc.JdbcUtils.QueryOptions;

public class JdbcUtilsSample {

    private static final String INSERT = "INSERT INTO person (name) VALUES (?)";

    static void main(String[] args) throws SQLException {
        // The in-memory database lives as long as this connection
        try (Connection conn = DriverManager.getConnection("jdbc:h2:mem:foundation")) {
            JdbcUtils.executeUpdate(
                    conn,
                    "CREATE TABLE person (id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,"
                            + " name VARCHAR(20) NOT NULL UNIQUE)",
                    JdbcParameters.none());

            List<Long> ids = JdbcUtils.inTransaction(
                    conn,
                    tx -> Stream.of("Ann", "Bob")
                            .flatMap(name -> insert(tx, name).stream())
                            .toList());
            System.out.println("Generated keys: " + ids);

            try {
                JdbcUtils.inTransaction(conn, tx -> {
                    insert(tx, "Carl");
                    return insert(tx, "Ann");
                });
            } catch (JdbcException e) {
                System.out.println("Rolled back: " + e.getMessage());
            }

            // Closing the stream releases its statement and result set
            try (Stream<String> names = JdbcUtils.stream(
                    conn,
                    "SELECT name FROM person ORDER BY id",
                    JdbcParameters.none(),
                    rs -> rs.getString(1),
                    QueryOptions.DEFAULT.withFetchSize(100))) {
                names.forEach(name -> System.out.println("Streamed: " + name));
            }
        }
    }

    private static List<Long> insert(Connection conn, String name) {
        return JdbcUtils.insertReturningKeys(conn, INSERT, JdbcParameters.of(name), rs -> rs.getLong(1), "id");
    }
}
