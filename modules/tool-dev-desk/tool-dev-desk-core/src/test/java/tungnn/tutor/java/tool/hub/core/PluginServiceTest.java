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
        assertTrue(s.isAllowed("docs-trans"));
    }

    @Test
    void allowListRestrictsToListedIds() {
        PluginService s = service(Set.of("base64", "docs-trans"));

        assertTrue(s.isAllowed("base64"));
        assertTrue(s.isAllowed("docs-trans"));
        assertFalse(s.isAllowed("med-doc-trans"));
    }
}
