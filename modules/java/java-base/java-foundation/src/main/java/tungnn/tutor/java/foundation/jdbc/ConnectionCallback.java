package tungnn.tutor.java.foundation.jdbc;

import java.sql.Connection;
import java.sql.SQLException;

@FunctionalInterface
public interface ConnectionCallback<T> {

    T apply(Connection conn) throws SQLException;
}
