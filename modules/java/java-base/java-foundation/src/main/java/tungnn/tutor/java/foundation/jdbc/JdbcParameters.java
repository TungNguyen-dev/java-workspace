package tungnn.tutor.java.foundation.jdbc;

import java.sql.JDBCType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public record JdbcParameters(List<Parameter> parameters) {

    public JdbcParameters {
        // List.copyOf would reject null elements, and null values are legitimate parameters
        parameters = (parameters == null) ? List.of() : Collections.unmodifiableList(new ArrayList<>(parameters));
    }

    public static JdbcParameters of(Object... values) {
        var result = new ArrayList<Parameter>();
        if (values != null) {
            for (int i = 0; i < values.length; i++) {
                result.add(new Parameter(i + 1, null, values[i]));
            }
        }
        return new JdbcParameters(result);
    }

    public record Parameter(int pos, JDBCType type, Object value) {

        public Parameter {
            if (pos <= 0) {
                throw new IllegalArgumentException("pos must be greater than 0: " + pos);
            }
        }
    }
}
