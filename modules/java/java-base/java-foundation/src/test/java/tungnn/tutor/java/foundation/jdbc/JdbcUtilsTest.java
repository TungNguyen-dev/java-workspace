package tungnn.tutor.java.foundation.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.JDBCType;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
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
    }

    @Test
    void queryMapsRowsBindsParametersAndClosesResources() throws SQLException {
        when(stmt.executeQuery()).thenReturn(rs);
        when(rs.next()).thenReturn(true, true, false);
        when(rs.getString("name")).thenReturn("a", "b");

        var params = new JdbcParameters(List.of(
                new JdbcParameters.Parameter(1, JDBCType.VARCHAR, "x"), new JdbcParameters.Parameter(2, null, null)));
        var names = JdbcUtils.query(conn, "select name from t where a = ? and b = ?", params, r -> r.getString("name"));

        assertThat(names).containsExactly("a", "b");
        verify(stmt).setObject(1, "x", JDBCType.VARCHAR);
        verify(stmt).setObject(2, null);
        var order = inOrder(rs, stmt);
        order.verify(rs).close();
        order.verify(stmt).close();
    }

    @Test
    void queryClosesResourcesWhenMapperFails() throws SQLException {
        when(stmt.executeQuery()).thenReturn(rs);
        when(rs.next()).thenReturn(true);

        assertThatThrownBy(() -> JdbcUtils.query(conn, "select 1", null, r -> {
                    throw new SQLException("bad row");
                }))
                .isInstanceOf(JdbcException.class)
                .hasMessageContaining("bad row")
                .hasMessageContaining("select 1")
                .hasCauseInstanceOf(SQLException.class);
        verify(rs).close();
        verify(stmt).close();
    }

    @Test
    void executeUpdateReturnsCountAndClosesStatement() throws SQLException {
        when(stmt.executeUpdate()).thenReturn(3);

        assertThat(JdbcUtils.executeUpdate(conn, "update t set a = ?", JdbcParameters.of("v")))
                .isEqualTo(3);
        verify(stmt).setObject(1, "v");
        verify(stmt).close();
    }

    @Test
    void executeBatchAddsEveryParameterSet() throws SQLException {
        when(stmt.executeBatch()).thenReturn(new int[] {1, 1});

        var result = JdbcUtils.executeBatch(
                conn, "insert into t values (?)", List.of(JdbcParameters.of("a"), JdbcParameters.of("b")));

        assertThat(result).containsExactly(1, 1);
        verify(stmt).setObject(1, "a");
        verify(stmt).setObject(1, "b");
        verify(stmt, org.mockito.Mockito.times(2)).addBatch();
        verify(stmt).close();
    }

    @Test
    void executeQueryReturnsAnOpenResultSetThatClosesItsStatement() throws SQLException {
        var statement = mock(Statement.class);
        when(conn.createStatement()).thenReturn(statement);
        when(statement.executeQuery("select 1")).thenReturn(rs);

        assertThat(JdbcUtils.executeQuery(conn, "select 1")).isSameAs(rs);
        verify(statement).closeOnCompletion();
        verify(statement, never()).close();
    }

    @Test
    void executeQueryClosesTheStatementWhenTheQueryFails() throws SQLException {
        var statement = mock(Statement.class);
        when(conn.createStatement()).thenReturn(statement);
        when(statement.executeQuery("select 1")).thenThrow(new SQLException("no table"));

        assertThatThrownBy(() -> JdbcUtils.executeQuery(conn, "select 1"))
                .isInstanceOf(JdbcException.class)
                .hasMessageContaining("no table");
        verify(statement).close();
    }

    @Test
    void oldDmlNamesDelegateAndAcceptANullBatch() throws SQLException {
        when(stmt.executeUpdate()).thenReturn(1);
        when(stmt.executeBatch()).thenReturn(new int[0]);

        assertThat(JdbcUtils.executeDMLQuery(conn, "delete from t", null)).isEqualTo(1);
        assertThat(JdbcUtils.executeBulkDMLQuery(conn, "delete from t", null)).isEmpty();
    }

    @Test
    void sqlFailureIsWrappedAndStatementClosed() throws SQLException {
        when(stmt.executeUpdate()).thenThrow(new SQLException("constraint violated"));

        assertThatThrownBy(() -> JdbcUtils.executeUpdate(conn, "delete from t", null))
                .isInstanceOf(JdbcException.class)
                .hasMessageContaining("constraint violated");
        verify(stmt).close();
    }
}
