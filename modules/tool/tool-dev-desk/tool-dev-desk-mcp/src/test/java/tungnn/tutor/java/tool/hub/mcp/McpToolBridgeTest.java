package tungnn.tutor.java.tool.hub.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import tools.jackson.databind.json.JsonMapper;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.hub.core.ToolRegistry;
import tungnn.tutor.java.tool.hub.core.job.JobHistory;
import tungnn.tutor.java.tool.hub.core.job.JobService;
import tungnn.tutor.java.tool.hub.core.job.JobStatus;
import tungnn.tutor.java.tool.hub.core.view.ResultView;
import tungnn.tutor.java.tool.hub.core.view.ResultViewFactory;

class McpToolBridgeTest {
    @TempDir
    private Path dir;

    private final ToolRegistry registry = new ToolRegistry();
    private final Set<String> hidden = new HashSet<>();
    private McpSyncServer server;
    private JobService jobs;
    private McpToolBridge bridge;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void open() {
        server = mock(McpSyncServer.class);
        ObjectProvider<McpSyncServer> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(server);
        var json = JsonMapper.builder().build();
        jobs = new JobService(new NoHistory());
        bridge = new McpToolBridge(
                provider,
                registry,
                hidden::contains,
                jobs,
                new ResultViewFactory(json),
                new McpOutputStore(dir.resolve("out")));
        bridge.start();
    }

    @AfterEach
    void close() {
        bridge.stop();
        jobs.shutdown();
    }

    @Test
    void publishesTheJobToolAndEveryRegisteredTool() {
        registry.register("p", new Echo("echo"), context());

        var captor = ArgumentCaptor.forClass(SyncToolSpecification.class);
        verify(server, org.mockito.Mockito.times(2)).addTool(captor.capture());
        assertEquals(
                List.of(McpResultMapper.JOB_TOOL, "echo"),
                captor.getAllValues().stream().map(s -> s.tool().name()).toList());
    }

    @Test
    void doesNotPublishAHiddenTool() {
        hidden.add("secret");

        registry.register("p", new Echo("echo"), context());
        registry.register("q", new Echo("secret"), context());

        var captor = ArgumentCaptor.forClass(SyncToolSpecification.class);
        verify(server, org.mockito.Mockito.atLeastOnce()).addTool(captor.capture());
        assertEquals(
                List.of(McpResultMapper.JOB_TOOL, "echo"),
                captor.getAllValues().stream().map(s -> s.tool().name()).toList());
    }

    @Test
    void removesAToolWhenItsPluginIsUnregistered() {
        registry.register("p", new Echo("echo"), context());

        registry.unregisterPlugin("p");

        verify(server).removeTool("echo");
    }

    @Test
    void doesNotRepublishAnUnchangedTool() {
        registry.register("p", new Echo("one"), context());
        registry.register("q", new Echo("two"), context());

        verify(server, never()).removeTool(any());
        verify(server, org.mockito.Mockito.times(3)).addTool(any());
    }

    @Test
    void runsAToolThroughAJobAndReturnsItsText() {
        registry.register("p", new Echo("echo"), context());
        var spec = specOf("echo");

        var result = spec.callHandler().apply(null, new CallToolRequest("echo", Map.of("text", "hi")));

        assertTrue(Boolean.FALSE.equals(result.isError()));
        assertEquals("echo:hi", ((TextContent) result.content().getFirst()).text());
    }

    @Test
    void reportsInvalidInputAndToolFailuresAsErrors() {
        registry.register("p", new Echo("echo"), context());
        registry.register("q", new Failing(), context());

        var invalid = specOf("echo").callHandler().apply(null, new CallToolRequest("echo", Map.of()));
        var failed = specOf("failing").callHandler().apply(null, new CallToolRequest("failing", Map.of()));

        assertTrue(invalid.isError());
        assertTrue(((TextContent) invalid.content().getFirst()).text().contains("text"));
        assertTrue(failed.isError());
        assertEquals("nope", ((TextContent) failed.content().getFirst()).text());
    }

    private SyncToolSpecification specOf(String name) {
        var captor = ArgumentCaptor.forClass(SyncToolSpecification.class);
        verify(server, org.mockito.Mockito.atLeastOnce()).addTool(captor.capture());
        return captor.getAllValues().stream()
                .filter(s -> s.tool().name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    private static ToolContext context() {
        return new ToolContext() {
            @Override
            public org.slf4j.Logger logger() {
                return org.slf4j.LoggerFactory.getLogger("test");
            }

            @Override
            public Path dataDir() {
                return Path.of("data");
            }
        };
    }

    private static final class NoHistory implements JobHistory {
        @Override
        public void start(String id, String owner, String toolId, Map<String, String> values, long startedAtMs) {}

        @Override
        public void finish(String id, JobStatus status, String error, ResultView result, ToolFile file) {}
    }

    private record Echo(String id) implements ToolExtension {
        @Override
        public ToolDescriptor descriptor() {
            return new ToolDescriptor(id, id, "Echo", "test");
        }

        @Override
        public List<ParamSpec> params() {
            return List.of(new ParamSpec("text", "string", true, "Text"));
        }

        @Override
        public ToolResult execute(ToolContext ctx, Map<String, Object> input) {
            return ToolResult.ok("echo:" + input.get("text"));
        }
    }

    private static final class Failing implements ToolExtension {
        @Override
        public ToolDescriptor descriptor() {
            return new ToolDescriptor("failing", "Failing", "Always fails", "test");
        }

        @Override
        public List<ParamSpec> params() {
            return List.of();
        }

        @Override
        public ToolResult execute(ToolContext ctx, Map<String, Object> input) throws ToolException {
            throw new ToolException("nope");
        }
    }
}
