package tungnn.tutor.java.tool.hub.app.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.McpSyncServer;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import tungnn.tutor.java.tool.hub.api.Experimental;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.hub.app.ui.ToolCatalog;
import tungnn.tutor.java.tool.hub.core.ToolRegistry;
import tungnn.tutor.java.tool.hub.core.job.JobService;
import tungnn.tutor.java.tool.hub.core.view.ResultViewFactory;
import tungnn.tutor.java.tool.hub.mcp.McpOutputStore;

class McpConfigTest {
    @TempDir
    private Path dir;

    @Test
    @SuppressWarnings("unchecked")
    void experimentalToolsAreNotPublishedOverMcp() {
        var registry = new ToolRegistry();
        registry.register("test", new Stable(), null);
        registry.register("test", new Draft(), null);
        var props = new Binder(new MapConfigurationPropertySource(Map.of("hub.show-experimental", "false")))
                .bind("hub", HubProperties.class)
                .get();
        McpSyncServer server = mock(McpSyncServer.class);
        ObjectProvider<McpSyncServer> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(server);
        var bridge = new McpConfig()
                .mcpToolBridge(
                        provider,
                        registry,
                        new ToolCatalog(registry, props),
                        mock(JobService.class),
                        mock(ResultViewFactory.class),
                        new McpOutputStore(dir));

        bridge.start();

        var captor = ArgumentCaptor.forClass(SyncToolSpecification.class);
        verify(server, atLeastOnce()).addTool(captor.capture());
        assertEquals(
                List.of("dev-desk-job", "stable"),
                captor.getAllValues().stream().map(s -> s.tool().name()).toList());
    }

    private static class Stable implements ToolExtension {
        @Override
        public ToolDescriptor descriptor() {
            return new ToolDescriptor("stable", "Stable", "d", "test");
        }

        @Override
        public List<ParamSpec> params() {
            return List.of();
        }

        @Override
        public ToolResult execute(ToolContext ctx, Map<String, Object> input) {
            return ToolResult.ok("");
        }
    }

    @Experimental
    private static final class Draft extends Stable {
        @Override
        public ToolDescriptor descriptor() {
            return new ToolDescriptor("draft", "Draft", "d", "test");
        }
    }
}
