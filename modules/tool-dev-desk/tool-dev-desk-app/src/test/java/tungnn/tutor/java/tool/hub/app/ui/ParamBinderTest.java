package tungnn.tutor.java.tool.hub.app.ui;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.hub.api.ParamSpec;

class ParamBinderTest {

    private static final List<FieldView> FIELDS = FieldViewFactory.of(List.of(
            new ParamSpec("preset", "string", false, "Preset", "value"),
            new ParamSpec("plain", "string", false, "Plain")));

    @Test
    void marksAClearedPreFilledFieldWithNull() {
        var input = ParamBinder.bind(FIELDS, Map.of("preset", "", "plain", ""), Map.of()).input();

        assertTrue(input.containsKey("preset"));
        assertNull(input.get("preset"));
        assertFalse(input.containsKey("plain"));
    }

    @Test
    void leavesOutAFieldThatWasNotSent() {
        var input = ParamBinder.bind(FIELDS, Map.of(), Map.of()).input();

        assertFalse(input.containsKey("preset"));
    }
}
