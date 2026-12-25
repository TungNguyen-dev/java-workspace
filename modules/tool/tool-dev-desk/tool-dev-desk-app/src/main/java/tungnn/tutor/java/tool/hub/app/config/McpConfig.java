package tungnn.tutor.java.tool.hub.app.config;

import io.modelcontextprotocol.server.McpSyncServer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tungnn.tutor.java.tool.hub.app.ui.ToolCatalog;
import tungnn.tutor.java.tool.hub.core.ToolRegistry;
import tungnn.tutor.java.tool.hub.core.job.JobService;
import tungnn.tutor.java.tool.hub.core.view.ResultViewFactory;
import tungnn.tutor.java.tool.hub.mcp.McpOutputStore;
import tungnn.tutor.java.tool.hub.mcp.McpToolBridge;

@Configuration(proxyBeanMethods = false)
public class McpConfig {
    @Bean
    McpOutputStore mcpOutputStore(HubProperties props) {
        return new McpOutputStore(props.dataDir().resolve("mcp-output"));
    }

    @Bean
    McpToolBridge mcpToolBridge(
            ObjectProvider<McpSyncServer> serverProvider,
            ToolRegistry registry,
            ToolCatalog catalog,
            JobService jobs,
            ResultViewFactory resultViews,
            McpOutputStore outputs) {
        return new McpToolBridge(serverProvider, registry, catalog::isHiddenAsExperimental, jobs, resultViews, outputs);
    }
}
