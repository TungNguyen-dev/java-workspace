package tungnn.tutor.java.tool.hub.app.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tungnn.tutor.java.tool.hub.app.config.HubProperties;
import tungnn.tutor.java.tool.hub.app.config.SecurityConfig;
import tungnn.tutor.java.tool.hub.app.job.JobService;
import tungnn.tutor.java.tool.hub.app.run.RunStore;
import tungnn.tutor.java.tool.hub.app.ui.ResultViewFactory;
import tungnn.tutor.java.tool.hub.app.ui.ToolCatalog;
import tungnn.tutor.java.tool.hub.core.ToolRegistry;

@WebMvcTest(ToolController.class)
@Import({
    SecurityConfig.class,
    ToolCatalog.class,
    ResultViewFactory.class,
    DownloadStore.class,
    JobService.class,
    RunStore.class
})
@EnableConfigurationProperties(HubProperties.class)
class McpSecurityTest {
    @TestConfiguration
    static class Registry {
        @Bean
        ToolRegistry toolRegistry() {
            return new ToolRegistry();
        }
    }

    @DynamicPropertySource
    static void dataDir(DynamicPropertyRegistry properties) throws IOException {
        String dir = Files.createTempDirectory("dev-desk-mcp-test").toString();
        properties.add("hub.data-dir", () -> dir);
    }

    @Autowired
    private MockMvc mvc;

    @Test
    void mcpEndpointNeedsNoCsrfTokenButRejectsForeignOrigins() throws Exception {
        // no MCP handler is registered in this slice: reaching it (404) means security let the request through
        mvc.perform(post("/mcp")).andExpect(status().isNotFound());
        mvc.perform(post("/mcp").header("Origin", "http://localhost:8080")).andExpect(status().isNotFound());
        mvc.perform(post("/mcp").header("Origin", "https://evil.example")).andExpect(status().isForbidden());
    }

    @Test
    void webFormsStillRequireCsrf() throws Exception {
        mvc.perform(post("/tools/anything")).andExpect(status().isForbidden());
    }
}
