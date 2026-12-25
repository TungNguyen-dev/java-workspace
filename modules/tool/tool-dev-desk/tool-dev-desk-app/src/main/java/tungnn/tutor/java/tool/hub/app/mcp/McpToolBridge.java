package tungnn.tutor.java.tool.hub.app.mcp;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.SmartLifecycle;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.app.ui.ToolCatalog;
import tungnn.tutor.java.tool.hub.core.ToolEntry;
import tungnn.tutor.java.tool.hub.core.ToolRegistry;
import tungnn.tutor.java.tool.hub.core.job.Job;
import tungnn.tutor.java.tool.hub.core.job.JobService;
import tungnn.tutor.java.tool.hub.core.job.JobToolContext;
import tungnn.tutor.java.tool.hub.core.view.FieldView;
import tungnn.tutor.java.tool.hub.core.view.FieldViewFactory;
import tungnn.tutor.java.tool.hub.core.view.ResultViewFactory;

@Component
public class McpToolBridge implements SmartLifecycle {
    private static final Logger log = LoggerFactory.getLogger(McpToolBridge.class);
    static final Duration DEFAULT_WAIT = Duration.ofSeconds(45);
    static final int MAX_WAIT_SECONDS = 50;

    private final ObjectProvider<McpSyncServer> serverProvider;
    private final ToolRegistry registry;
    private final ToolCatalog catalog;
    private final JobService jobs;
    private final ResultViewFactory resultViews;
    private final McpOutputStore outputs;
    private final Map<String, Tool> published = new LinkedHashMap<>();
    private McpSyncServer server;

    public McpToolBridge(
            ObjectProvider<McpSyncServer> serverProvider,
            ToolRegistry registry,
            ToolCatalog catalog,
            JobService jobs,
            ResultViewFactory resultViews,
            McpOutputStore outputs) {
        this.serverProvider = serverProvider;
        this.registry = registry;
        this.catalog = catalog;
        this.jobs = jobs;
        this.resultViews = resultViews;
        this.outputs = outputs;
    }

    @Override
    public synchronized void start() {
        server = serverProvider.getIfAvailable();
        if (server == null) return;
        server.addTool(jobToolSpec());
        registry.addChangeListener(this::sync);
        sync();
    }

    @Override
    public synchronized void stop() {
        server = null;
    }

    @Override
    public synchronized boolean isRunning() {
        return server != null;
    }

    synchronized void sync() {
        if (server == null) return;
        Map<String, ToolExtension> wanted = new LinkedHashMap<>();
        for (ToolExtension ext : registry.all()) {
            String id = ext.descriptor().id();
            if (!catalog.isHiddenAsExperimental(id)) wanted.put(McpSchemaUtils.toolName(id), ext);
        }
        for (String name : List.copyOf(published.keySet())) {
            if (!wanted.containsKey(name)) {
                server.removeTool(name);
                published.remove(name);
            }
        }
        wanted.forEach((name, ext) -> {
            Tool tool = toolOf(name, ext);
            Tool previous = published.get(name);
            if (tool.equals(previous)) return;
            if (previous != null) server.removeTool(name);
            String id = ext.descriptor().id();
            server.addTool(new SyncToolSpecification(tool, (exchange, request) -> call(id, request)));
            published.put(name, tool);
        });
        log.info("MCP tools published: {}", published.keySet());
    }

    private static Tool toolOf(String name, ToolExtension ext) {
        List<FieldView> fields = FieldViewFactory.of(ext.params());
        return Tool.builder()
                .name(name)
                .title(ext.descriptor().name())
                .description(McpSchemaUtils.description(ext.descriptor()))
                .inputSchema(McpSchemaUtils.inputSchema(fields))
                .build();
    }

    private CallToolResult call(String id, CallToolRequest request) {
        Optional<ToolEntry> entry = registry.entry(id);
        if (entry.isEmpty()) return McpResultMapper.text("Tool '" + id + "' is no longer available", true);
        ToolEntry target = entry.get();
        Map<String, Object> args = request.arguments() == null ? Map.of() : request.arguments();
        var bound = McpInputBinder.bind(FieldViewFactory.of(target.extension().params()), args);
        if (!bound.errors().isEmpty()) {
            return McpResultMapper.text("Invalid input:\n- " + String.join("\n- ", bound.errors()), true);
        }
        Job job = jobs.submit(
                ownerOf(),
                id,
                bound.values(),
                running -> target.extension().execute(new JobToolContext(target.context(), running), bound.input()),
                (result, ms) -> resultViews.create(result, ms, outputs::write));
        return settle(job, DEFAULT_WAIT);
    }

    private SyncToolSpecification jobToolSpec() {
        Map<String, Object> schema = Map.of(
                "type",
                "object",
                "properties",
                Map.of(
                        "jobId", Map.of("type", "string", "description", "Id returned by a tool that is still running"),
                        "action",
                                Map.of(
                                        "type",
                                        "string",
                                        "enum",
                                        List.of("status", "continue", "cancel"),
                                        "description",
                                        "status waits for the result (default); continue releases a tool that waits"
                                                + " for you; cancel stops the job"),
                        "waitSeconds",
                                Map.of(
                                        "type",
                                        "number",
                                        "description",
                                        "How long to wait for the result, 0-" + MAX_WAIT_SECONDS + " (default 45)")),
                "required",
                List.of("jobId"));
        Tool tool = Tool.builder()
                .name(McpResultMapper.JOB_TOOL)
                .title("Dev Desk job")
                .description("Check, continue or cancel a Dev Desk tool run that did not finish within one call.")
                .inputSchema(schema)
                .build();
        return new SyncToolSpecification(tool, (exchange, request) -> jobCall(request));
    }

    private CallToolResult jobCall(CallToolRequest request) {
        Map<String, Object> args = request.arguments() == null ? Map.of() : request.arguments();
        String jobId = String.valueOf(args.getOrDefault("jobId", ""));
        String action = String.valueOf(args.getOrDefault("action", "status"));
        String owner = ownerOf();
        Optional<Job> job = jobs.find(owner, jobId);
        if (job.isEmpty()) {
            return McpResultMapper.text("No job '" + jobId + "': it does not exist or has expired", true);
        }
        switch (action) {
            case "status" -> {}
            case "continue" -> {
                if (!jobs.resume(owner, jobId)) {
                    return McpResultMapper.text("Job " + jobId + " is not waiting to continue", true);
                }
            }
            case "cancel" -> {
                return jobs.cancel(owner, jobId)
                        ? McpResultMapper.text("Job " + jobId + " was cancelled", false)
                        : McpResultMapper.text("Job " + jobId + " has already finished", true);
            }
            default -> {
                return McpResultMapper.text("Unknown action '" + action + "'", true);
            }
        }
        return settle(job.get(), waitOf(args.get("waitSeconds")));
    }

    private static Duration waitOf(Object raw) {
        if (!(raw instanceof Number n)) return DEFAULT_WAIT;
        return Duration.ofSeconds(Math.clamp(n.longValue(), 0, MAX_WAIT_SECONDS));
    }

    private static CallToolResult settle(Job job, Duration wait) {
        try {
            job.awaitSettled(wait);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return McpResultMapper.of(job);
    }

    // matches ToolController.ownerOf so runs started over MCP show up in the web UI history
    private static String ownerOf() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken
                ? "anonymous"
                : auth.getName();
    }
}
