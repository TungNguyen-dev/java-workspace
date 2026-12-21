package tungnn.tutor.java.tool.hub.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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

    @Test
    void createsExtensionsWithThePluginAsContextClassLoader(@TempDir Path dir) throws Exception {
        var registry = new ToolRegistry();
        var plugins = Files.createDirectories(dir.resolve("plugins"));
        var zip = probePlugin(dir.resolve("build"), plugins);
        var before = Thread.currentThread().getContextClassLoader();

        new PluginService(plugins, dir.resolve("data"), Set.of(), registry).loadOne(zip);

        assertTrue(registry.entry("probe").isPresent());
        assertSame(before, Thread.currentThread().getContextClassLoader());
    }

    private static Path probePlugin(Path build, Path plugins) throws IOException {
        var source = Files.createDirectories(build.resolve("src")).resolve("ProbeTool.java");
        Files.writeString(source, PROBE_SOURCE);
        var classes = Files.createDirectories(build.resolve("classes"));
        var result = ToolProvider.getSystemJavaCompiler()
                .run(
                        null,
                        null,
                        null,
                        "-proc:none",
                        "-classpath",
                        System.getProperty("java.class.path"),
                        "-d",
                        classes.toString(),
                        source.toString());
        assertEquals(0, result);

        var zip = plugins.resolve("probe.zip");
        try (var out = new ZipOutputStream(Files.newOutputStream(zip))) {
            addEntry(out, "plugin.properties", "plugin.id=probe\nplugin.version=1.0.0\n".getBytes());
            addEntry(out, "classes/META-INF/extensions.idx", "ProbeTool\n".getBytes());
            addEntry(out, "classes/ProbeTool.class", Files.readAllBytes(classes.resolve("ProbeTool.class")));
        }
        return zip;
    }

    private static void addEntry(ZipOutputStream out, String name, byte[] content) throws IOException {
        out.putNextEntry(new ZipEntry(name));
        out.write(content);
        out.closeEntry();
    }

    private static final String PROBE_SOURCE =
            """
            import java.util.List;
            import java.util.Map;
            import org.pf4j.Extension;
            import tungnn.tutor.java.tool.hub.api.*;

            @Extension
            public class ProbeTool implements ToolExtension {
                public ProbeTool() {
                    if (Thread.currentThread().getContextClassLoader() != ProbeTool.class.getClassLoader()) {
                        throw new IllegalStateException("context class loader is not the plugin's");
                    }
                }

                @Override
                public ToolDescriptor descriptor() {
                    return new ToolDescriptor("probe", "Probe", "d", "c", ToolLayout.FORM);
                }

                @Override
                public List<ParamSpec> params() {
                    return List.of();
                }

                @Override
                public ToolResult execute(ToolContext context, Map<String, Object> input) {
                    return null;
                }
            }
            """;
}
