package tungnn.tutor.java.foundation.jdbc.extractor.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import org.junit.jupiter.api.Test;

class DatabaseSchemaTest {

    @Test
    void copiesMapsKeepingOrderAndNullValues() {
        var source = new LinkedHashMap<String, DatabaseSchema.ViewModel>();
        source.put("z", null);
        source.put("a", new DatabaseSchema.ViewModel("a", "select 1", null));

        var schema = new DatabaseSchema(null, null, source, null, null, null, null, null);
        source.clear();

        assertThat(schema.views()).containsOnlyKeys("z", "a");
        assertThat(schema.views().keySet()).containsExactly("z", "a");
        assertThat(schema.tables()).isEmpty();
        assertThatThrownBy(() -> schema.views().put("n", null)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void copiesListsInModels() {
        var columns = new ArrayList<>(List.of("id"));
        var primaryKey = new DatabaseSchema.PrimaryKeyModel("pk", columns);
        columns.add("other");

        assertThat(primaryKey.columns()).containsExactly("id");
        assertThat(new DatabaseSchema.UniqueKeyModel("uk", null).columns()).isEmpty();
    }
}
