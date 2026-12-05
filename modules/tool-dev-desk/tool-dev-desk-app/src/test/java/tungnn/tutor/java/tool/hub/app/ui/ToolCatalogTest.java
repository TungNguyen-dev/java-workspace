package tungnn.tutor.java.tool.hub.app.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.hub.api.Experimental;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.hub.core.ToolRegistry;

class ToolCatalogTest {

    private static class Plain implements ToolExtension {
        private final String id;
        private final String category;

        Plain(String id, String category) {
            this.id = id;
            this.category = category;
        }

        @Override
        public ToolDescriptor descriptor() {
            return new ToolDescriptor(id, id.toUpperCase(), "d", category);
        }

        @Override
        public List<tungnn.tutor.java.tool.hub.api.ParamSpec> params() {
            return List.of();
        }

        @Override
        public ToolResult execute(ToolContext ctx, Map<String, Object> input) {
            return null;
        }
    }

    @Experimental
    private static final class Draft extends Plain {
        Draft(String id, String category) {
            super(id, category);
        }
    }

    private static ToolRegistry registry(ToolExtension... tools) {
        var registry = new ToolRegistry();
        for (var tool : tools) {
            registry.register("test", tool, null);
        }
        return registry;
    }

    private static final ToolExtension[] TOOLS = {
        new Plain("b", "web"),
        new Plain("a", "web"),
        new Plain("c", "document"),
        new Plain("d", "encoding"),
        new Draft("e", "pipeline")
    };

    @Test
    void experimentalToolsAreHiddenUnlessEnabled() {
        var hidden = new ToolCatalog(registry(TOOLS), false, List.of(), List.of());
        var shown = new ToolCatalog(registry(TOOLS), true, List.of(), List.of());

        assertTrue(hidden.find("e").isEmpty());
        assertTrue(!hidden.grouped().containsKey("pipeline"));
        assertTrue(shown.find("e").isPresent());
        assertTrue(shown.grouped().containsKey("pipeline"));
    }

    @Test
    void categoriesFollowTheConfiguredOrderThenAlphabet() {
        var catalog = new ToolCatalog(registry(TOOLS), true, List.of("Web", "encoding"), List.of());

        assertEquals(
                List.of("web", "encoding", "document", "pipeline"),
                List.copyOf(catalog.grouped().keySet()));
    }

    @Test
    void toolsFollowTheConfiguredOrderThenName() {
        var catalog = new ToolCatalog(registry(TOOLS), true, List.of(), List.of("b"));

        assertEquals(
                List.of("b", "a"),
                catalog.grouped().get("web").stream().map(ToolView::id).toList());
    }
}
