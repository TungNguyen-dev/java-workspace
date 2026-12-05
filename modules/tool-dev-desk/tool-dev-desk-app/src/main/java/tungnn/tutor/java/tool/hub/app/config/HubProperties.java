package tungnn.tutor.java.tool.hub.app.config;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("hub")
public record HubProperties(
        @DefaultValue("plugins") Path pluginsDir,
        @DefaultValue("data") Path dataDir,
        @DefaultValue("true") boolean watch,
        Set<String> allowedPlugins,
        @DefaultValue("false") boolean showExperimental,
        @DefaultValue Sidebar sidebar,
        @DefaultValue Security security) {

    public HubProperties {
        pluginsDir = resolve(pluginsDir);
        dataDir = resolve(dataDir);
        allowedPlugins = normalize(allowedPlugins);
    }

    private static List<String> names(List<String> raw) {
        if (raw == null) return List.of();
        return raw.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private static Set<String> normalize(Set<String> raw) {
        if (raw == null) return Set.of();
        return raw.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    private static Path resolve(Path path) {
        String raw = path.toString();
        if (raw.equals("~") || raw.startsWith("~/")) {
            raw = System.getProperty("user.home") + raw.substring(1);
        }
        return Path.of(raw).toAbsolutePath().normalize();
    }

    public record Sidebar(List<String> categories, List<String> tools) {
        public Sidebar {
            categories = names(categories);
            tools = names(tools);
        }
    }

    public record Security(
            @DefaultValue("admin") String username,
            @DefaultValue("") String password) {
        public boolean enabled() {
            return password != null && !password.isBlank();
        }
    }
}
