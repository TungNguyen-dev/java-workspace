package tungnn.tutor.java.tool.hub.core.pipeline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.hub.core.DefaultToolContext;
import tungnn.tutor.java.tool.hub.core.ToolRegistry;

class PipelineToolTest {

    private final ToolRegistry registry = new ToolRegistry();
    private final List<String> executed = new ArrayList<>();

    private void register(String id, Behaviour behaviour) {
        var tool = new ToolExtension() {
            @Override
            public ToolDescriptor descriptor() {
                return new ToolDescriptor(id, id, id, "test");
            }

            @Override
            public List<ParamSpec> params() {
                return List.of(
                        new ParamSpec("file", "file", true, "File"),
                        new ParamSpec("suffix", "string", true, "Suffix", id),
                        new ParamSpec("upper", "boolean", false, "Upper", "false"));
            }

            @Override
            public ToolResult execute(ToolContext ctx, Map<String, Object> input) throws ToolException {
                executed.add(id);
                return behaviour.run(input);
            }
        };
        registry.register(id, tool, new DefaultToolContext(LoggerFactory.getLogger(id), Path.of("data")));
    }

    private static ToolResult append(Map<String, Object> input) {
        var file = (ToolFile) input.get("file");
        var text = new String(file.content(), StandardCharsets.UTF_8) + "+" + input.get("suffix");
        if (Boolean.TRUE.equals(input.get("upper"))) {
            text = text.toUpperCase();
        }
        return ToolResult.ok(new ToolFile("out.txt", "text/plain", text.getBytes(StandardCharsets.UTF_8)));
    }

    private PipelineTool pipeline(PipelineStep... steps) {
        return new PipelineTool(new PipelineDefinition("demo", "Demo", null, null, List.of(steps)), registry);
    }

    private static PipelineStep step(String toolId, Map<String, String> params) {
        return new PipelineStep(toolId, null, params, null);
    }

    private static Map<String, Object> input(Object... extra) {
        var map = new java.util.HashMap<String, Object>();
        map.put("file", new ToolFile("in.txt", "text/plain", "in".getBytes(StandardCharsets.UTF_8)));
        for (int i = 0; i < extra.length; i += 2) {
            map.put((String) extra[i], extra[i + 1]);
        }
        return map;
    }

    private static String textOf(ToolResult result) {
        return new String(assertInstanceOf(ToolFile.class, result.data()).content(), StandardCharsets.UTF_8);
    }

    @Test
    void forwardsTheGateOfAStepToThePipelineContext() throws ToolException {
        var gates = new ArrayList<String>();
        var tool = new ToolExtension() {
            @Override
            public ToolDescriptor descriptor() {
                return new ToolDescriptor("gated", "gated", "gated", "test");
            }

            @Override
            public List<ParamSpec> params() {
                return List.of(new ParamSpec("file", "file", true, "File"));
            }

            @Override
            public ToolResult execute(ToolContext ctx, Map<String, Object> input) throws ToolException {
                try {
                    ctx.awaitContinue("ready?");
                } catch (InterruptedException e) {
                    throw new ToolException("Cancelled", e);
                }
                return ToolResult.ok(input.get("file"));
            }
        };
        registry.register("gated", tool, new DefaultToolContext(LoggerFactory.getLogger("gated"), Path.of("data")));
        var outer = new ToolContext() {
            @Override
            public org.slf4j.Logger logger() {
                return LoggerFactory.getLogger("outer");
            }

            @Override
            public Path dataDir() {
                return Path.of("data");
            }

            @Override
            public void awaitContinue(String message) {
                gates.add(message);
            }
        };

        pipeline(step("gated", Map.of())).execute(outer, input());

        assertEquals(List.of("ready?"), gates);
    }

    @Test
    void prefixesConditionsAndSkipsHiddenStepParams() throws ToolException {
        var received = new ArrayList<Map<String, Object>>();
        var tool = new ToolExtension() {
            @Override
            public ToolDescriptor descriptor() {
                return new ToolDescriptor("conditional", "conditional", "conditional", "test");
            }

            @Override
            public List<ParamSpec> params() {
                return List.of(
                        new ParamSpec("file", "file", true, "File"),
                        new ParamSpec("mode", "enum:a|b", true, "Mode", "a"),
                        new ParamSpec("extra", "string", true, "Extra").withVisibleWhen("mode=b"));
            }

            @Override
            public ToolResult execute(ToolContext ctx, Map<String, Object> in) {
                received.add(in);
                return ToolResult.ok(in.get("file"));
            }
        };
        registry.register(
                "conditional", tool, new DefaultToolContext(LoggerFactory.getLogger("conditional"), Path.of("data")));
        var pipeline = pipeline(step("conditional", Map.of()));

        assertEquals("s1.mode=b", pipeline.params().get(2).visibleWhen());
        pipeline.execute(null, input());
        assertTrue(!received.getFirst().containsKey("extra"));
    }

    @Test
    void passesTheOutputOfEachStepToTheNext() throws ToolException {
        register("a", PipelineToolTest::append);
        register("b", PipelineToolTest::append);

        var result = pipeline(step("a", null), step("b", Map.of("upper", "true"))).execute(null, input());

        assertEquals("IN+A+B", textOf(result));
        assertTrue(result.message().contains("2. b"));
    }

    @Test
    void userInputOverridesTheDefinition() throws ToolException {
        register("a", PipelineToolTest::append);

        var result = pipeline(step("a", Map.of("suffix", "defined"))).execute(null, input("s1.suffix", "typed"));

        assertEquals("in+typed", textOf(result));
    }

    @Test
    void exposesPrefixedParamsWithoutTheChainedInput() {
        register("a", PipelineToolTest::append);
        register("b", PipelineToolTest::append);

        var params = pipeline(step("a", null), step("b", Map.of("suffix", "x"))).params();

        assertEquals(
                List.of("file", "s1.suffix", "s1.upper", "s2.suffix", "s2.upper"),
                params.stream().map(ParamSpec::name).toList());
        assertEquals("x", params.get(3).defaultValue());
        assertEquals("Step 2: b", params.get(3).group());
    }

    @Test
    void namesTheFailingStep() {
        register("a", PipelineToolTest::append);
        register("b", in -> {
            throw new ToolException("broken");
        });

        var error = assertThrows(
                ToolException.class,
                () -> pipeline(step("a", null), step("b", null)).execute(null, input()));

        assertEquals("Step 2 (b): broken", error.getMessage());
    }

    @Test
    void runsNothingWhenAToolIsMissing() {
        register("a", PipelineToolTest::append);
        var tool = pipeline(step("a", null), step("gone", null));

        var error = assertThrows(ToolException.class, () -> tool.execute(null, input()));

        assertTrue(error.getMessage().startsWith("Step 2 (gone)"));
        assertTrue(executed.isEmpty());
        assertTrue(tool.params().getFirst().hint().contains("Not available: gone"));
    }

    @Test
    void rejectsAnUnknownParameterBeforeRunning() {
        register("a", PipelineToolTest::append);

        assertThrows(
                ToolException.class,
                () -> pipeline(step("a", Map.of("typo", "1"))).execute(null, input()));
        assertTrue(executed.isEmpty());
    }

    @Test
    void stopsWhenAMiddleStepReturnsNoFile() {
        register("a", in -> ToolResult.ok("text only"));
        register("b", PipelineToolTest::append);

        assertThrows(
                ToolException.class,
                () -> pipeline(step("a", null), step("b", null)).execute(null, input()));
        assertEquals(List.of("a"), executed);
    }

    @Test
    void reloadsPipelinesWhenTheFilesChange(@TempDir Path data) throws Exception {
        var service = new PipelineService(data, registry);
        var file = Files.createDirectories(data.resolve("pipelines")).resolve("demo.json");
        Files.writeString(file, "{\"id\":\"demo\",\"steps\":[{\"toolId\":\"a\"}]}");
        service.reloadIfChanged();
        assertTrue(registry.entry("pipeline-demo").isPresent());

        Files.writeString(file, "not json");
        service.reloadIfChanged();

        assertTrue(registry.entry("pipeline-demo").isEmpty());
    }

    private interface Behaviour {
        ToolResult run(Map<String, Object> input) throws ToolException;
    }

    private void registerTyped(String id) {
        registry.register(
                id,
                new ToolExtension() {
                    @Override
                    public ToolDescriptor descriptor() {
                        return new ToolDescriptor(id, id, id, "test");
                    }

                    @Override
                    public List<ParamSpec> params() {
                        return List.of(
                                new ParamSpec("file", "file", true, "File"),
                                new ParamSpec("provider", "enum:one|two", true, "Provider", "one"),
                                new ParamSpec("flag", "boolean", false, "Flag", "true"),
                                new ParamSpec("count", "number", false, "Count"),
                                new ParamSpec("note", "string", false, "Note", "default note"));
                    }

                    @Override
                    public ToolResult execute(ToolContext ctx, Map<String, Object> input) {
                        executed.add(id + " " + input.get("note"));
                        return ToolResult.ok(input.get("file"));
                    }
                },
                new DefaultToolContext(LoggerFactory.getLogger(id), Path.of("data")));
    }

    @Test
    void rejectsPresetValuesTheFormCannotShow() {
        registerTyped("t");
        for (var preset : List.of(
                Map.of("provider", "three"),
                Map.of("provider", "One"),
                Map.of("flag", "True"),
                Map.of("count", "many"))) {
            var error = assertThrows(
                    ToolException.class,
                    () -> pipeline(step("t", preset)).execute(null, input("s1.provider", "one")));

            assertTrue(error.getMessage().contains("invalid value"), error.getMessage());
        }
        assertTrue(executed.isEmpty());
    }

    @Test
    void doesNotRestoreTheDefaultOfAClearedField() throws ToolException {
        registerTyped("t");

        pipeline(step("t", Map.of("note", "preset"))).execute(null, input("s1.note", null));

        assertEquals(List.of("t null"), executed);
    }

    @Test
    void stopsAfterAnIncompleteStepAndKeepsItsFile() throws ToolException {
        register("a", in -> ToolResult.incomplete(in.get("file"), "FAILED"));
        register("b", PipelineToolTest::append);

        var result = pipeline(step("a", null), step("b", null)).execute(null, input());

        assertTrue(result.incomplete());
        assertEquals("in", textOf(result));
        assertTrue(result.message().contains("FAILED"));
        assertTrue(result.message().contains("Pipeline stopped"));
        assertEquals(List.of("a"), executed);
    }
}
