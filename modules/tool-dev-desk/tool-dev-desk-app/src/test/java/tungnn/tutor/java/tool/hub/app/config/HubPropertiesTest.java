package tungnn.tutor.java.tool.hub.app.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
}
