package tungnn.tutor.java.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LayerRulesTest {

    // the groups a group may use besides base
    private static final Map<String, Set<String>> USABLE_GROUPS = Map.of(
            "benchmark", Set.of("tool", "composite", "component"),
            "sample", Set.of("composite", "component"),
            "app", Set.of("app", "tool"),
            "tool", Set.of("tool", "composite", "component"),
            "spring", Set.of("spring", "composite", "component"),
            "composite", Set.of("composite", "component"),
            "component", Set.of("component"),
            "base", Set.of("base"));
    private static final Map<String, Path> FOLDER_BY_GROUP = Map.of(
            "base", Path.of("modules", "java", "java-base"),
            "component", Path.of("modules", "java", "java-infra", "java-component"),
            "composite", Path.of("modules", "java", "java-infra", "java-composite"),
            "benchmark", Path.of("modules", "benchmark"),
            "sample", Path.of("modules", "java", "java-sample"),
            "standalone", Path.of("modules", "java"),
            "tool", Path.of("modules", "tool"),
            "app", Path.of("modules", "tool"),
            "spring", Path.of("modules", "spring"));

    record Layer(String group, int tier) {

        boolean mayUse(Layer target) {
            // base is the foundation that the root pom hands to every module, standalone ones included
            if (target.group.equals("base") && !group.equals("base")) {
                return true;
            }
            return target.tier < tier
                    && USABLE_GROUPS.getOrDefault(group, Set.of()).contains(target.group);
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
                if (!layers.get(module).mayUse(layers.get(dependency))) {
                    violations.add(module + " -> " + dependency);
                }
            }
        }

        assertThat(violations).isEmpty();
    }

    @Test
    void shouldReachTheClaudeCliThroughJavaAiFromToolCore() throws IOException {
        var toolCore = workspaceRoot().resolve(Path.of("modules", "tool", "tool-core"));
        var violations = new TreeSet<String>();
        for (var module : workspace.artifactIds()) {
            if (workspace.directoryOf(module).startsWith(toolCore)
                    && workspace.dependenciesOf(module).contains("java-claude")) {
                violations.add(module + " -> java-claude");
            }
        }

        assertThat(violations).isEmpty();
    }

    @Test
    void shouldKeepEveryModuleInTheFolderOfItsGroup() {
        var root = workspaceRoot();
        var misplaced = new TreeSet<String>();
        for (var module : workspace.artifactIds()) {
            var path = root.relativize(workspace.directoryOf(module));
            var expected = module.equals("workspace-rules")
                    ? Path.of("modules", module)
                    : FOLDER_BY_GROUP.get(layers.get(module).group());
            if (!path.startsWith(expected)) {
                misplaced.add(module + " in " + path);
            }
        }

        assertThat(misplaced).isEmpty();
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

    private static InputStream resource(String name) {
        return LayerRulesTest.class.getResourceAsStream(name);
    }
}
