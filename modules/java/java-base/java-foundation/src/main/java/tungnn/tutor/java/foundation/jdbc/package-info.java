/**
 * Thin helpers over plain JDBC.
 *
 * <p>Resource ownership: {@link tungnn.tutor.java.foundation.jdbc.JdbcUtils} closes the statements and result sets it
 * creates and never closes a {@link java.sql.Connection} passed by the caller. Connections it takes from a
 * {@link javax.sql.DataSource} are closed before the method returns. A stream releases its statement when it is
 * exhausted or fails, and must still be closed by the caller in case it is not fully consumed.
 *
 * <p>Transactions: {@code inTransaction} commits on success and rolls back on any failure. If auto-commit is already
 * off, the work joins the caller's transaction and nothing is committed or rolled back. If the rollback itself fails,
 * auto-commit is left off, because turning it on would commit the open transaction, and the caller should discard the
 * connection.
 */
package tungnn.tutor.java.foundation.jdbc;
