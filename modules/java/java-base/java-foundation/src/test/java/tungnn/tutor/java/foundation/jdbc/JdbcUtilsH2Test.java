package tungnn.tutor.java.foundation.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.JDBCType;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JdbcUtilsH2Test {

    private static final String INSERT = "insert into person (name) values (?)";
    private static final String COUNT = "select count(*) from person";

    private JdbcDataSource dataSource;
    private Connection conn;

    @BeforeEach
    void setUp() throws SQLException {
        dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        conn = dataSource.getConnection();
        JdbcUtils.executeUpdate(
                conn, "create table person (id bigint generated always as identity primary key, name varchar)", null);
    }

    @AfterEach
    void tearDown() throws SQLException {
        JdbcUtils.executeUpdate(conn, "shutdown", null);
        conn.close();
    }

    @Test
    void returnsIdentityKeys() {
        var first = JdbcUtils.insertReturningKeys(
                conn, INSERT, JdbcUtils.JdbcParameters.of("a"), rs -> rs.getLong(1), "id");
        var second = JdbcUtils.insertReturningKeys(
                conn,
                INSERT,
                JdbcUtils.JdbcParameters.of(JdbcUtils.JdbcParameters.typed(JDBCType.VARCHAR, null)),
                rs -> rs.getLong(1));

        assertThat(first).containsExactly(1L);
        assertThat(second).containsExactly(2L);
    }

    @Test
    void queriesValuesAndRows() {
        JdbcUtils.executeBatch(
                conn, INSERT, List.of(JdbcUtils.JdbcParameters.of("a"), JdbcUtils.JdbcParameters.of("b")));

        assertThat(JdbcUtils.queryValue(conn, COUNT, JdbcUtils.JdbcParameters.none(), Long.class))
                .contains(2L);
        assertThat(JdbcUtils.queryOne(
                        conn,
                        "select name from person where name = ?",
                        JdbcUtils.JdbcParameters.of("z"),
                        rs -> rs.getString(1)))
                .isEmpty();
        assertThatThrownBy(() -> JdbcUtils.queryOne(conn, "select name from person", null, rs -> rs.getString(1)))
                .hasMessageStartingWith("Expected at most one row");
    }

    @Test
    void rollsBackAFailedTransaction() throws SQLException {
        assertThatThrownBy(() -> JdbcUtils.inTransaction(conn, c -> {
                    JdbcUtils.executeUpdate(c, INSERT, JdbcUtils.JdbcParameters.of("a"));
                    throw new IllegalStateException("boom");
                }))
                .hasMessage("boom");

        assertThat(conn.getAutoCommit()).isTrue();
        assertThat(JdbcUtils.queryValue(conn, COUNT, null, Long.class)).contains(0L);
    }

    @Test
    void streamsManyRowsWithAFetchSize() throws SQLException {
        JdbcUtils.executeBatch(
                conn,
                INSERT,
                IntStream.range(0, 1000)
                        .mapToObj(i -> JdbcUtils.JdbcParameters.of("p" + i))
                        .toList());

        try (var names = JdbcUtils.stream(
                conn,
                "select name from person order by id",
                null,
                rs -> rs.getString(1),
                JdbcUtils.QueryOptions.DEFAULT.withFetchSize(50))) {
            assertThat(names.toList()).hasSize(1000).startsWith("p0").endsWith("p999");
        }
        assertThat(conn.isClosed()).isFalse();
    }

    @Test
    void dataSourceVariantsCommitAndRead() {
        var keys = JdbcUtils.inTransaction(
                dataSource,
                c -> JdbcUtils.insertReturningKeys(
                        c, INSERT, JdbcUtils.JdbcParameters.of("a"), rs -> rs.getLong(1), "id"));

        assertThat(keys).containsExactly(1L);
        assertThat(JdbcUtils.<Optional<Long>>withConnection(
                        dataSource, c -> JdbcUtils.queryValue(c, COUNT, null, Long.class)))
                .contains(1L);
    }
}
