package tungnn.tutor.java.foundation.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.JDBCType;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class JdbcUtilsTest {

    private Connection conn;
    private PreparedStatement stmt;
    private ResultSet rs;

    @BeforeEach
    void setUp() throws SQLException {
        conn = mock(Connection.class);
        stmt = mock(PreparedStatement.class);
        rs = mock(ResultSet.class);
        when(conn.prepareStatement(anyString())).thenReturn(stmt);
        when(conn.prepareStatement(anyString(), anyInt(), anyInt())).thenReturn(stmt);
        when(stmt.executeQuery()).thenReturn(rs);
    }

    @Test
    void queryMapsRowsBindsParametersAndClosesResources() throws SQLException {
        when(rs.next()).thenReturn(true, true, false);
        when(rs.getString("name")).thenReturn("a", "b");

        var params = JdbcUtils.JdbcParameters.of(JdbcUtils.JdbcParameters.typed(JDBCType.VARCHAR, "x"), null);
        var names = JdbcUtils.query(conn, "select name from t", params, r -> r.getString("name"));

        assertThat(names).containsExactly("a", "b");
        verify(stmt).setObject(1, "x", JDBCType.VARCHAR);
        verify(stmt).setObject(2, null);
        verify(stmt, never()).setFetchSize(anyInt());
        verify(stmt, never()).setQueryTimeout(anyInt());
        var order = inOrder(rs, stmt);
        order.verify(rs).close();
        order.verify(stmt).close();
        verify(conn, never()).close();
    }

    @Test
    void queryAppliesFetchSizeAndRoundedTimeout() throws SQLException {
        var options = JdbcUtils.QueryOptions.DEFAULT.withFetchSize(50).withQueryTimeout(Duration.ofMillis(2001));

        JdbcUtils.query(conn, "select 1", null, r -> r.getString(1), options);

        verify(stmt).setFetchSize(50);
        verify(stmt).setQueryTimeout(3);
    }

    @Test
    void queryClosesResourcesWhenMapperFails() throws SQLException {
        when(rs.next()).thenReturn(true);

        assertThatThrownBy(() -> JdbcUtils.query(conn, "select 1", null, r -> {
                    throw new SQLException("bad row");
                }))
                .isInstanceOf(JdbcException.class)
                .hasMessageContaining("bad row")
                .hasCauseInstanceOf(SQLException.class);
        verify(rs).close();
        verify(stmt).close();
    }

    @Test
    void failureMessageDescribesTheErrorAndTruncatesTheSql() throws SQLException {
        var error = new SQLException("duplicate", "23505", 7);
        error.setNextException(new SQLException("detail"));
        when(stmt.executeUpdate()).thenThrow(error);
        var sql = "x".repeat(250);

        assertThatThrownBy(() -> JdbcUtils.executeUpdate(conn, sql, null))
                .hasMessage("Update execution error: duplicate (SQLState 23505, error code 7); next: detail [sql="
                        + "x".repeat(200) + "...]")
                .hasCause(error);
        verify(stmt).close();
    }

    @Test
    void executeUpdateReturnsCount() throws SQLException {
        when(stmt.executeUpdate()).thenReturn(3);

        assertThat(JdbcUtils.executeUpdate(conn, "update t set a = ?", JdbcUtils.JdbcParameters.of("v")))
                .isEqualTo(3);
        verify(stmt).setObject(1, "v");
        verify(stmt).close();
    }

    @Test
    void queryOneReturnsTheSingleRow() throws SQLException {
        when(rs.next()).thenReturn(true, false);
        when(rs.getString(1)).thenReturn("a");

        assertThat(JdbcUtils.queryOne(conn, "select 1", null, r -> r.getString(1)))
                .contains("a");
        verify(stmt).setMaxRows(2);
    }

    @Test
    void queryOneIsEmptyWithoutARowOrForANullValue() throws SQLException {
        when(rs.next()).thenReturn(false, true, false);

        assertThat(JdbcUtils.queryOne(conn, "select 1", null, r -> "a")).isEmpty();
        assertThat(JdbcUtils.queryOne(conn, "select 1", null, r -> null)).isEmpty();
    }

    @Test
    void queryOneRejectsASecondRow() throws SQLException {
        when(rs.next()).thenReturn(true, true);

        assertThatThrownBy(() -> JdbcUtils.queryOne(conn, "select 1", null, r -> "a"))
                .isInstanceOf(JdbcException.class)
                .hasMessage("Expected at most one row but got more [sql=select 1]");
        verify(rs).close();
        verify(stmt).close();
    }

    @Test
    void queryValueReadsTheFirstColumnAsTheType() throws SQLException {
        when(rs.next()).thenReturn(true, false);
        when(rs.getObject(1, Long.class)).thenReturn(5L);

        assertThat(JdbcUtils.queryValue(conn, "select 1", null, Long.class)).contains(5L);
    }

    @Test
    void executeBatchAddsEveryParameterSet() throws SQLException {
        when(stmt.executeBatch()).thenReturn(new int[] {1, 1});

        var result = JdbcUtils.executeBatch(
                conn,
                "insert into t values (?)",
                List.of(JdbcUtils.JdbcParameters.of("a"), JdbcUtils.JdbcParameters.of("b")));

        assertThat(result).containsExactly(1, 1);
        verify(stmt).setObject(1, "a");
        verify(stmt).setObject(1, "b");
        verify(stmt, times(2)).addBatch();
        verify(stmt).close();
    }

    @Test
    void executeBatchDoesNotPrepareAnEmptyBatch() {
        assertThat(JdbcUtils.executeBatch(conn, "delete from t", List.of())).isEmpty();
        verifyNoInteractions(conn);
    }

    @Test
    void insertReturningKeysAsksForGeneratedKeys() throws SQLException {
        when(conn.prepareStatement("insert", Statement.RETURN_GENERATED_KEYS)).thenReturn(stmt);
        when(stmt.getGeneratedKeys()).thenReturn(rs);
        when(rs.next()).thenReturn(true, true, false);
        when(rs.getLong(1)).thenReturn(1L, 2L);

        assertThat(JdbcUtils.insertReturningKeys(conn, "insert", null, r -> r.getLong(1)))
                .containsExactly(1L, 2L);
        verify(stmt).executeUpdate();
        verify(rs).close();
        verify(stmt).close();
    }

    @Test
    void insertReturningKeysAsksForTheNamedColumns() throws SQLException {
        var columns = new String[] {"id"};
        when(conn.prepareStatement("insert", columns)).thenReturn(stmt);
        when(stmt.getGeneratedKeys()).thenReturn(rs);

        assertThat(JdbcUtils.insertReturningKeys(conn, "insert", null, r -> r.getLong(1), columns))
                .isEmpty();
        verify(conn).prepareStatement("insert", columns);
        verify(stmt).close();
    }

    @Nested
    class Streaming {

        @Test
        void isLazyAndClosesItselfAfterTheLastRow() throws SQLException {
            when(rs.next()).thenReturn(true, false);
            var options = JdbcUtils.QueryOptions.DEFAULT.withFetchSize(10);

            var stream = JdbcUtils.stream(conn, "select 1", null, r -> "a", options);

            verify(conn).prepareStatement("select 1", ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY);
            verify(stmt).setFetchSize(10);
            verify(stmt).executeQuery();
            verify(rs, never()).next();
            assertThat(stream.toList()).containsExactly("a");
            var order = inOrder(rs, stmt);
            order.verify(rs).close();
            order.verify(stmt).close();
            stream.close();
            verify(rs, times(1)).close();
            verify(stmt, times(1)).close();
            verify(conn, never()).close();
        }

        @Test
        void closeReleasesAnUnfinishedStreamOnce() throws SQLException {
            when(rs.next()).thenReturn(true);

            try (var stream = JdbcUtils.stream(conn, "select 1", null, r -> "a")) {
                assertThat(stream.findFirst()).contains("a");
                verify(stmt, never()).close();
                stream.close();
            }

            verify(rs, times(1)).close();
            verify(stmt, times(1)).close();
        }

        @Test
        void closeKeepsTheSecondFailureAsSuppressed() throws SQLException {
            var first = new SQLException("result set");
            var second = new SQLException("statement");
            doThrow(first).when(rs).close();
            doThrow(second).when(stmt).close();
            var stream = JdbcUtils.stream(conn, "select 1", null, r -> "a");

            assertThatThrownBy(stream::close).isInstanceOf(JdbcException.class).hasCause(first);
            assertThat(first.getSuppressed()).containsExactly(second);
        }

        @Test
        void releasesAndWrapsAnIterationFailure() throws SQLException {
            when(rs.next()).thenThrow(new SQLException("lost"));
            var stream = JdbcUtils.stream(conn, "select 1", null, r -> "a");

            assertThatThrownBy(stream::toList).isInstanceOf(JdbcException.class).hasMessageContaining("lost");
            verify(rs).close();
            verify(stmt).close();
        }

        @Test
        void releasesWhenTheConsumerFails() throws SQLException {
            when(rs.next()).thenReturn(true);
            var stream = JdbcUtils.stream(conn, "select 1", null, r -> "a");

            assertThatThrownBy(() -> stream.forEach(row -> {
                        throw new IllegalStateException("boom");
                    }))
                    .isInstanceOf(IllegalStateException.class);
            verify(rs).close();
            verify(stmt).close();
        }

        @Test
        void closesTheStatementWhenExecutionFails() throws SQLException {
            when(stmt.executeQuery()).thenThrow(new SQLException("no table"));

            assertThatThrownBy(() -> JdbcUtils.stream(conn, "select 1", null, r -> "a"))
                    .isInstanceOf(JdbcException.class)
                    .hasMessageContaining("no table");
            verify(stmt).close();
            verify(conn, never()).close();
        }
    }

    @Nested
    class Transactions {

        @BeforeEach
        void autoCommitOn() throws SQLException {
            when(conn.getAutoCommit()).thenReturn(true);
        }

        @Test
        void commitsAndRestoresAutoCommit() throws SQLException {
            assertThat(JdbcUtils.<String>inTransaction(conn, c -> "done")).isEqualTo("done");

            var order = inOrder(conn);
            order.verify(conn).setAutoCommit(false);
            order.verify(conn).commit();
            order.verify(conn).setAutoCommit(true);
            verify(conn, never()).rollback();
            verify(conn, never()).close();
        }

        @Test
        void joinsTheCallersTransaction() throws SQLException {
            when(conn.getAutoCommit()).thenReturn(false);
            var error = new SQLException("bad");

            assertThat(JdbcUtils.<String>inTransaction(conn, c -> "done")).isEqualTo("done");
            assertThatThrownBy(() -> JdbcUtils.inTransaction(conn, c -> {
                        throw error;
                    }))
                    .hasMessageStartingWith("Transaction failed: bad")
                    .hasCause(error);

            verify(conn, never()).setAutoCommit(false);
            verify(conn, never()).setAutoCommit(true);
            verify(conn, never()).commit();
            verify(conn, never()).rollback();
        }

        @Test
        void rollsBackAndWrapsASqlFailure() throws SQLException {
            var error = new SQLException("bad", "42000", 1);

            assertThatThrownBy(() -> JdbcUtils.inTransaction(conn, c -> {
                        throw error;
                    }))
                    .isInstanceOf(JdbcException.class)
                    .hasMessage("Transaction failed: bad (SQLState 42000, error code 1)")
                    .hasCause(error);

            var order = inOrder(conn);
            order.verify(conn).rollback();
            order.verify(conn).setAutoCommit(true);
            verify(conn, never()).commit();
        }

        @Test
        void rethrowsUncheckedFailuresAsTheyAre() throws SQLException {
            var runtime = new IllegalStateException("runtime");
            var error = new AssertionError("error");

            assertThat(catchThrowable(() -> JdbcUtils.inTransaction(conn, c -> {
                        throw runtime;
                    })))
                    .isSameAs(runtime);
            assertThat(catchThrowable(() -> JdbcUtils.inTransaction(conn, c -> {
                        throw error;
                    })))
                    .isSameAs(error);
            verify(conn, times(2)).rollback();
            verify(conn, times(2)).setAutoCommit(true);
        }

        @Test
        void rollsBackWhenCommitFails() throws SQLException {
            var error = new SQLException("commit");
            doThrow(error).when(conn).commit();

            assertThatThrownBy(() -> JdbcUtils.inTransaction(conn, c -> "done")).hasCause(error);
            verify(conn).rollback();
            verify(conn).setAutoCommit(true);
        }

        @Test
        void leavesAutoCommitOffWhenTheRollbackFails() throws SQLException {
            var rollback = new SQLException("rollback");
            doThrow(rollback).when(conn).rollback();
            var primary = new IllegalStateException("work");

            assertThat(catchThrowable(() -> JdbcUtils.inTransaction(conn, c -> {
                        throw primary;
                    })))
                    .isSameAs(primary);
            assertThat(primary.getSuppressed()).containsExactly(rollback);
            verify(conn).setAutoCommit(false);
            verify(conn, never()).setAutoCommit(true);
        }

        @Test
        void closesTheDataSourceConnectionWhenTheRollbackFails() throws SQLException {
            var dataSource = mock(DataSource.class);
            when(dataSource.getConnection()).thenReturn(conn);
            var error = new SQLException("work");
            var rollback = new SQLException("rollback");
            doThrow(rollback).when(conn).rollback();

            var failure = catchThrowable(() -> JdbcUtils.inTransaction(dataSource, c -> {
                throw error;
            }));

            assertThat(failure).isInstanceOf(JdbcException.class).hasCause(error);
            assertThat(failure.getSuppressed()).containsExactly(rollback);
            verify(conn, never()).setAutoCommit(true);
            verify(conn).close();
        }

        @Test
        void suppressesARestoreFailureAfterARollback() throws SQLException {
            var restore = new SQLException("restore");
            doThrow(restore).when(conn).setAutoCommit(true);
            var primary = new IllegalStateException("work");

            assertThat(catchThrowable(() -> JdbcUtils.inTransaction(conn, c -> {
                        throw primary;
                    })))
                    .isSameAs(primary);
            assertThat(primary.getSuppressed()).containsExactly(restore);
        }

        @Test
        void reportsARestoreFailureAfterACommit() throws SQLException {
            var restore = new SQLException("restore");
            doThrow(restore).when(conn).setAutoCommit(true);

            assertThatThrownBy(() -> JdbcUtils.inTransaction(conn, c -> "done"))
                    .isInstanceOf(JdbcException.class)
                    .hasMessageStartingWith("Cannot restore auto-commit: restore")
                    .hasCause(restore);
        }

        @Test
        void dataSourceVariantsCloseTheConnectionTheyOpen() throws SQLException {
            var dataSource = mock(DataSource.class);
            when(dataSource.getConnection()).thenReturn(conn);

            assertThat(JdbcUtils.<String>withConnection(dataSource, c -> "a")).isEqualTo("a");
            assertThat(JdbcUtils.<String>inTransaction(dataSource, c -> "b")).isEqualTo("b");
            verify(conn, times(2)).close();
            verify(conn).commit();
        }

        @Test
        void dataSourceFailureIsWrapped() throws SQLException {
            var dataSource = mock(DataSource.class);
            when(dataSource.getConnection()).thenThrow(new SQLException("down"));

            assertThatThrownBy(() -> JdbcUtils.withConnection(dataSource, c -> "a"))
                    .isInstanceOf(JdbcException.class)
                    .hasMessageStartingWith("Connection error: down");
        }
    }
}
