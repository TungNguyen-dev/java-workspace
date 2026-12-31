package tungnn.tutor.java.foundation.jdbc;

import java.sql.SQLType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public record JdbcParameters(List<Object> values) {

    public JdbcParameters {
        // List.copyOf would reject null elements, and null values are legitimate parameters
        values = (values == null) ? List.of() : Collections.unmodifiableList(new ArrayList<>(values));
    }

    public static JdbcParameters of(Object... values) {
        return new JdbcParameters(values == null ? null : Arrays.asList(values));
    }

    public static JdbcParameters none() {
        return new JdbcParameters(null);
    }

    public static Typed typed(SQLType type, Object value) {
        return new Typed(type, value);
    }

    public record Typed(SQLType type, Object value) {

        public Typed {
            Objects.requireNonNull(type, "type must not be null");
        }
    }
}
