package tungnn.tutor.java.tool.hub.app.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

class HubPropertiesTest {
    private static HubProperties bind(Map<String, String> source) {
        return new Binder(new MapConfigurationPropertySource(source))
                .bind("hub", HubProperties.class)
                .get();
    }

    @Test
    void missingKeyAllowsAll() {
        assertTrue(bind(Map.of("hub.watch", "true")).allowedPlugins().isEmpty());
    }

    @Test
    void emptyValueAllowsAll() {
        assertTrue(bind(Map.of("hub.allowed-plugins", "")).allowedPlugins().isEmpty());
    }

    @Test
    void blankValueAllowsAll() {
        assertTrue(bind(Map.of("hub.allowed-plugins", " ")).allowedPlugins().isEmpty());
    }

    @Test
    void commaSeparatedValueIsTrimmed() {
        assertEquals(
                Set.of("base64", "docs-trans"),
                bind(Map.of("hub.allowed-plugins", "base64, docs-trans")).allowedPlugins());
    }

    @Test
    void experimentalToolsAreHiddenAndSidebarOrderIsEmptyByDefault() {
        var props = bind(Map.of("hub.watch", "true"));

        assertFalse(props.showExperimental());
        assertTrue(props.sidebar().categories().isEmpty());
        assertTrue(props.sidebar().tools().isEmpty());
    }

    @Test
    void sidebarOrderAndExperimentalFlagAreBound() {
        var props = bind(Map.of(
                "hub.show-experimental", "true",
                "hub.sidebar.categories[0]", " web ",
                "hub.sidebar.categories[1]", "document",
                "hub.sidebar.tools[0]", "base64"));

        assertTrue(props.showExperimental());
        assertEquals(List.of("web", "document"), props.sidebar().categories());
        assertEquals(List.of("base64"), props.sidebar().tools());
    }
}
