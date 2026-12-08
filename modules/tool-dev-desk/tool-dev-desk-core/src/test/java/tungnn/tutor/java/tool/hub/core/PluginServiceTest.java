package tungnn.tutor.java.tool.hub.core;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PluginServiceTest {
    private static PluginService service(Set<String> allowed) {
        return new PluginService(Path.of("plugins"), Path.of("data"), allowed, new ToolRegistry());
    }

    @Test
    void emptyAllowListAllowsEverything() {
        PluginService s = service(Set.of());

        assertTrue(s.isAllowed("base64"));
        assertTrue(s.isAllowed("doc-trans"));
    }

    @Test
    void allowListRestrictsToListedIds() {
        PluginService s = service(Set.of("base64", "doc-trans"));

        assertTrue(s.isAllowed("base64"));
        assertTrue(s.isAllowed("doc-trans"));
        assertFalse(s.isAllowed("tcm-book-trans"));
    }
}
