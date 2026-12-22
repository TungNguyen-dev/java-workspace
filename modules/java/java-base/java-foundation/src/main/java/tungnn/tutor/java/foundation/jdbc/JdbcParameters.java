package tungnn.tutor.java.foundation.jdbc;

import java.sql.JDBCType;
import java.util.List;

public record JdbcParameters(List<Parameter> parameters) {

    public JdbcParameters {
        parameters = (parameters == null) ? List.of() : List.copyOf(parameters);
    }

    public record Parameter(int pos, JDBCType type, Object value) {}
}
