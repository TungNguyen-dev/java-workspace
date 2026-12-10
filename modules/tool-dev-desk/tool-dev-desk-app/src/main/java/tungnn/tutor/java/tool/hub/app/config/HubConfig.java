package tungnn.tutor.java.tool.hub.app.config;

import java.io.IOException;
import java.nio.file.Files;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tungnn.tutor.java.tool.hub.app.mcp.McpOutputStore;
import tungnn.tutor.java.tool.hub.core.PluginService;
import tungnn.tutor.java.tool.hub.core.ToolRegistry;
import tungnn.tutor.java.tool.hub.core.pipeline.PipelineService;

@Configuration(proxyBeanMethods = false)
public class HubConfig {
    @Bean
    ToolRegistry toolRegistry() {
        return new ToolRegistry();
    }

    @Bean(initMethod = "loadAll", destroyMethod = "shutdown")
    PluginService pluginService(HubProperties props, ToolRegistry registry) throws IOException {
        Files.createDirectories(props.pluginsDir());
        return new PluginService(props.pluginsDir(), props.dataDir(), props.allowedPlugins(), registry);
    }

    @Bean(initMethod = "reload")
    PipelineService pipelineService(HubProperties props, ToolRegistry registry, PluginService pluginService) {
        return new PipelineService(props.dataDir(), registry);
    }

    @Bean
    PipelineWatcherLifecycle pipelineWatcherLifecycle(HubProperties props, PipelineService service) {
        return new PipelineWatcherLifecycle(props, service);
    }

    @Bean
    PluginWatcherLifecycle pluginWatcherLifecycle(HubProperties props, PluginService service) {
        return new PluginWatcherLifecycle(props, service);
    }

    @Bean
    McpOutputStore mcpOutputStore(HubProperties props) {
        return new McpOutputStore(props.dataDir().resolve("mcp-output"));
    }
}
