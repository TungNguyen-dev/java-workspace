package tungnn.tutor.java.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LayerRulesTest {

    private static final Set<String> SHARED = Set.of("java-logging", "java-testing", "java-lib");
    private static final Map<String, Integer> GROUP_ORDER = Map.of("core", 0, "infra", 1, "tool", 2, "app", 3);

    record Layer(String group, int tier) {

        boolean mayUse(Layer target) {
            var order = GROUP_ORDER.get(group);
            var targetOrder = GROUP_ORDER.get(target.group);
            if (order == null || targetOrder == null || target.tier >= tier) {
                return false;
            }
            return order - targetOrder == 0 || order - targetOrder == 1;
        }
    }

    private static WorkspaceModules workspace;
    private static Map<String, Layer> layers;

    @BeforeAll
    static void load() throws IOException {
        workspace = WorkspaceModules.load(workspaceRoot());
        layers = readLayers();
    }

    @Test
    void shouldAssignALayerToEveryModule() {
        assertThat(layers.keySet()).containsExactlyInAnyOrderElementsOf(workspace.artifactIds());
    }

    @Test
    void shouldOnlyDependOnTheLayerBelow() throws IOException {
        var violations = new TreeSet<String>();
        for (var module : workspace.artifactIds()) {
            for (var dependency : workspace.dependenciesOf(module)) {
                if (!SHARED.contains(dependency) && !layers.get(module).mayUse(layers.get(dependency))) {
                    violations.add(module + " -> " + dependency);
                }
            }
        }

        // a line that is no longer violated must be removed, so that the list only shrinks
        assertThat(violations).containsExactlyInAnyOrderElementsOf(knownViolations());
    }

    private static Path workspaceRoot() {
        var directory = Path.of("").toAbsolutePath();
        while (!Files.isDirectory(directory.resolve("modules"))) {
            directory = directory.getParent();
        }
        return directory;
    }

    private static Map<String, Layer> readLayers() throws IOException {
        var properties = new Properties();
        try (var in = resource("/layers.properties")) {
            properties.load(in);
        }
        var result = new HashMap<String, Layer>();
        for (var name : properties.stringPropertyNames()) {
            var parts = properties.getProperty(name).split(",");
            result.put(name, new Layer(parts[0].strip(), Integer.parseInt(parts[1].strip())));
        }
        return result;
    }

    private static List<String> knownViolations() throws IOException {
        try (var in = resource("/known-violations.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .map(String::strip)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .toList();
        }
    }

    private static InputStream resource(String name) {
        return LayerRulesTest.class.getResourceAsStream(name);
    }
}
