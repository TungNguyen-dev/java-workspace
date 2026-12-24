package tungnn.tutor.java.tool.hub.app.web;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.hub.app.config.HubProperties;
import tungnn.tutor.java.tool.hub.app.config.SecurityConfig;
import tungnn.tutor.java.tool.hub.app.job.JobService;
import tungnn.tutor.java.tool.hub.app.job.JobStatus;
import tungnn.tutor.java.tool.hub.app.run.RunStore;
import tungnn.tutor.java.tool.hub.app.ui.ResultView;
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
class ToolControllerTest {
    @TestConfiguration
    static class Registry {
        @Bean
        ToolRegistry toolRegistry() {
            return new ToolRegistry();
        }
    }

    @DynamicPropertySource
    static void dataDir(DynamicPropertyRegistry properties) throws IOException {
        String dir = Files.createTempDirectory("dev-desk-test").toString();
        properties.add("hub.data-dir", () -> dir);
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ToolRegistry registry;

    @Autowired
    private RunStore runs;

    private CountDownLatch release;

    @BeforeEach
    void setUp() {
        release = new CountDownLatch(1);
    }

    @AfterEach
    void tearDown() {
        release.countDown();
        registry.unregisterAll();
    }

    @ParameterizedTest
    @EnumSource(value = ToolLayout.class, names = "AUTO", mode = EnumSource.Mode.EXCLUDE)
    void showsARunningJobThenItsResult(ToolLayout layout) throws Exception {
        register(layout);
        String jobUrl = submit("hello");

        mvc.perform(get(jobUrl))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-job-status-url")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"_csrf\"")));
        mvc.perform(get(jobUrl + "/status")).andExpect(jsonPath("$.status").value("RUNNING"));

        release.countDown();
        awaitStatus(jobUrl, "SUCCEEDED");

        mvc.perform(get(jobUrl))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("echo:hello")))
                .andExpect(content()
                        .string(org.hamcrest.Matchers.not(
                                org.hamcrest.Matchers.containsString("data-job-status-url"))));
    }

    @Test
    void listsFinishedRunsInTheHistory() throws Exception {
        register(ToolLayout.FORM);
        release.countDown();
        String jobUrl = submit("remember me");
        awaitStatus(jobUrl, "SUCCEEDED");

        mvc.perform(get("/runs"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(jobUrl)));
    }

    @Test
    void rendersTheVisibilityCondition() throws Exception {
        register(ToolLayout.FORM);

        mvc.perform(get("/tools/echo"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-visible-when=\"text=x\"")));
    }

    @Test
    void filtersTheHistoryAndShowsToolNames() throws Exception {
        register(ToolLayout.FORM);
        runs.start("filtered", "anonymous", "echo", Map.of(), System.currentTimeMillis());
        runs.finish("filtered", JobStatus.CANCELLED, null, null, null);

        mvc.perform(get("/runs").param("tool", "echo").param("status", "cancelled"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("badge-cancelled")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(">Echo<")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/jobs/filtered")));
        mvc.perform(get("/runs").param("tool", "missing"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("No runs to show")));
        mvc.perform(get("/runs").param("status", "bogus")).andExpect(status().isOk());
    }

    @Test
    void reopensAStoredRunThatIsNoLongerInMemory() throws Exception {
        register(ToolLayout.FORM);
        var view = new ResultView(ResultView.Kind.FILE, null, List.of(), List.of(), "stale", "out.txt", 3, null, 5);
        runs.start("stored", "anonymous", "echo", Map.of("text", "earlier input"), System.currentTimeMillis());
        runs.finish("stored", JobStatus.SUCCEEDED, null, view, new ToolFile("out.txt", "text/plain", "abc".getBytes()));

        mvc.perform(get("/tools/echo/jobs/stored"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("earlier input")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/runs/stored/file")));
        mvc.perform(get("/runs/stored/file")).andExpect(content().string("abc"));
        mvc.perform(get("/runs/missing/file")).andExpect(status().isNotFound());
    }

    @Test
    void cancelsARunningJob() throws Exception {
        register(ToolLayout.FORM);
        String jobUrl = submit("hello");

        mvc.perform(post(jobUrl + "/cancel").with(csrf())).andExpect(redirectedUrl(jobUrl));

        mvc.perform(get(jobUrl + "/status")).andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(get(jobUrl)).andExpect(content().string(org.hamcrest.Matchers.containsString("Cancelled by user")));
    }

    @Test
    void showsAContinueButtonUntilTheJobIsResumed() throws Exception {
        register(ToolLayout.FORM, true);
        release.countDown();
        String jobUrl = submit("hello");
        awaitStatus(jobUrl, "\"awaiting\":true");

        mvc.perform(get(jobUrl))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("ready?")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(jobUrl + "/continue")));

        mvc.perform(post(jobUrl + "/continue").with(csrf())).andExpect(redirectedUrl(jobUrl));

        awaitStatus(jobUrl, "SUCCEEDED");
    }

    @Test
    void rendersInvalidInputWithoutStartingAJob() throws Exception {
        register(ToolLayout.FORM);

        mvc.perform(post("/tools/echo").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Invalid input")));
    }

    @Test
    void reportsUnknownJobs() throws Exception {
        register(ToolLayout.FORM);

        mvc.perform(get("/tools/echo/jobs/missing/status")).andExpect(status().isNotFound());
        mvc.perform(get("/tools/echo/jobs/missing")).andExpect(redirectedUrl("/tools/echo"));
    }

    private String submit(String text) throws Exception {
        String url = mvc.perform(post("/tools/echo").with(csrf()).param("text", text))
                .andExpect(status().is3xxRedirection())
                .andReturn()
                .getResponse()
                .getRedirectedUrl();
        assertTrue(url != null && url.startsWith("/tools/echo/jobs/"));
        return url;
    }

    private void awaitStatus(String jobUrl, String expected) throws Exception {
        for (int attempt = 0; attempt < 500; attempt++) {
            String body = mvc.perform(get(jobUrl + "/status"))
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            if (body.contains(expected)) return;
            Thread.sleep(10);
        }
        throw new AssertionError("Job never reached " + expected);
    }

    private void register(ToolLayout layout) {
        register(layout, false);
    }

    private void register(ToolLayout layout, boolean gated) {
        CountDownLatch gate = release;
        registry.register(
                "test",
                new ToolExtension() {
                    @Override
                    public ToolDescriptor descriptor() {
                        return new ToolDescriptor("echo", "Echo", "Echoes text", "test", layout);
                    }

                    @Override
                    public List<ParamSpec> params() {
                        return List.of(
                                new ParamSpec("text", "textarea", true, "Text"),
                                new ParamSpec("note", "string", false, "Note").withVisibleWhen("text=x"));
                    }

                    @Override
                    public ToolResult execute(ToolContext ctx, Map<String, Object> input) {
                        try {
                            if (gated) ctx.awaitContinue("ready?");
                            gate.await();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                        return ToolResult.ok("echo:" + input.get("text"));
                    }
                },
                null);
    }
}
