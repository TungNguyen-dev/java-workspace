package tungnn.tutor.java.tool.hub.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ParamSpecOptionsTest {

    private static final ParamSpec MODEL = new ParamSpec("model", "enum:m1|m2", true, "Model")
            .withOptionsBy("provider", Map.of("a", List.of("m1"), "b", List.of("m2")));

    @Test
    void listsTheOptionsOfTheControllerValue() {
        assertEquals(List.of("m1"), MODEL.allowedOptions("a").orElseThrow());
        assertTrue(MODEL.allowedOptions("unknown").isEmpty());
    }

    @Test
    void doesNotRestrictWithoutAControllerValue() {
        assertTrue(MODEL.allowedOptions(null).isEmpty());
        assertTrue(MODEL.allowedOptions(" ").isEmpty());
        assertTrue(new ParamSpec("x", "string", false, "X").allowedOptions("a").isEmpty());
    }

    @Test
    void keepsTheOptionsThroughOtherWithMethods() {
        var spec = MODEL.withMcpHint("hint").withVisibleWhen("flag=true").withLocked();

        assertEquals("provider", spec.optionsBy());
        assertEquals(List.of("m2"), spec.allowedOptions("b").orElseThrow());
    }

    @Test
    void rejectsAControllerWithoutOptions() {
        var plain = new ParamSpec("model", "enum:m1", true, "Model");

        assertThrows(IllegalArgumentException.class, () -> plain.withOptionsBy(" ", Map.of()));
        assertThrows(IllegalArgumentException.class, () -> plain.withOptionsBy("provider", null));
    }
}
