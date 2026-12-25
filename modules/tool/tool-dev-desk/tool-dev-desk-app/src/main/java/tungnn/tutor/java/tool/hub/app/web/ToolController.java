package tungnn.tutor.java.tool.hub.app.web;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.app.run.Run;
import tungnn.tutor.java.tool.hub.app.run.RunStore;
import tungnn.tutor.java.tool.hub.app.run.RunSummary;
import tungnn.tutor.java.tool.hub.app.ui.BindResult;
import tungnn.tutor.java.tool.hub.app.ui.ParamBinder;
import tungnn.tutor.java.tool.hub.app.ui.ToolCatalog;
import tungnn.tutor.java.tool.hub.app.ui.ToolView;
import tungnn.tutor.java.tool.hub.core.ToolEntry;
import tungnn.tutor.java.tool.hub.core.ToolRegistry;
import tungnn.tutor.java.tool.hub.core.job.Job;
import tungnn.tutor.java.tool.hub.core.job.JobService;
import tungnn.tutor.java.tool.hub.core.job.JobStatus;
import tungnn.tutor.java.tool.hub.core.job.JobToolContext;
import tungnn.tutor.java.tool.hub.core.view.FieldView;
import tungnn.tutor.java.tool.hub.core.view.ResultView;
import tungnn.tutor.java.tool.hub.core.view.ResultViewFactory;

@Controller
public class ToolController {
    private static final Logger log = LoggerFactory.getLogger(ToolController.class);
    private final ToolCatalog catalog;
    private final ToolRegistry registry;
    private final ResultViewFactory resultViews;
    private final DownloadStore downloads;
    private final JobService jobs;
    private final RunStore runs;
    private static final int RUNS_PER_PAGE = 50;

    public ToolController(
            ToolCatalog catalog,
            ToolRegistry registry,
            ResultViewFactory resultViews,
            DownloadStore downloads,
            JobService jobs,
            RunStore runs) {
        this.runs = runs;
        this.jobs = jobs;
        this.catalog = catalog;
        this.registry = registry;
        this.resultViews = resultViews;
        this.downloads = downloads;
    }

    private String notFound(String id, RedirectAttributes ra) {
        String message = catalog.isHiddenAsExperimental(id)
                ? "Tool '" + id + "' is experimental and hidden. Set DEV_DESK_SHOW_EXPERIMENTAL=true to show it."
                : "Tool '" + id + "' does not exist or the plugin has been removed.";
        ra.addFlashAttribute("flash", message);
        return "redirect:/";
    }

    // The login user owns a download, not the HTTP session: a long run or a session change must not break the link
    private static String ownerOf(HttpServletRequest request) {
        return request.getUserPrincipal() == null
                ? "anonymous"
                : request.getUserPrincipal().getName();
    }

    private static MediaType safeMediaType(String type) {
        try {
            return MediaType.parseMediaType(type);
        } catch (RuntimeException e) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    @ModelAttribute
    void common(Model model) {
        Map<String, List<ToolView>> grouped = catalog.grouped();
        model.addAttribute("catalog", grouped);
        model.addAttribute(
                "toolCount", grouped.values().stream().mapToInt(List::size).sum());
    }

    @GetMapping("/")
    public String index() {
        return "index";
    }

    @GetMapping("/tools/{id}")
    public String show(@PathVariable String id, Model model, RedirectAttributes ra) {
        Optional<ToolView> tool = catalog.find(id);
        if (tool.isEmpty()) return notFound(id, ra);
        Map<String, String> defaults = new LinkedHashMap<>();
        for (FieldView f : tool.get().fields()) {
            if (f.defaultValue() != null) defaults.put(f.name(), f.defaultValue());
        }
        return render(model, tool.get(), defaults, Map.of(), null, null);
    }

    @PostMapping("/tools/{id}")
    public String run(
            @PathVariable String id,
            @RequestParam Map<String, String> params,
            HttpServletRequest request,
            Model model,
            RedirectAttributes ra) {
        Optional<ToolEntry> entry = registry.entry(id);
        Optional<ToolView> found = entry.flatMap(e -> catalog.view(e.extension()));
        if (found.isEmpty()) return notFound(id, ra);
        ToolView tool = found.get();
        Map<String, List<MultipartFile>> files =
                request instanceof MultipartHttpServletRequest mr ? mr.getMultiFileMap() : Map.of();
        BindResult bound = ParamBinder.bind(tool.fields(), params, files);
        if (bound.hasErrors()) {
            return render(model, tool, params, bound.errors(), null, "Invalid input");
        }
        // resolved here because the request is recycled before the job finishes
        String owner = ownerOf(request);
        ToolEntry target = entry.get();
        Map<String, Object> input = bound.input();
        Map<String, String> values = new LinkedHashMap<>(params);
        values.remove("_csrf");
        Job job = jobs.submit(
                owner,
                id,
                values,
                running -> target.extension().execute(new JobToolContext(target.context(), running), input),
                (result, ms) -> resultViews.create(result, ms, file -> downloads.put(owner, file)));
        return redirectToJob(id, job.id());
    }

    @GetMapping("/tools/{id}/jobs/{jobId}")
    public String job(
            @PathVariable String id,
            @PathVariable String jobId,
            HttpServletRequest request,
            Model model,
            RedirectAttributes ra) {
        Optional<ToolView> tool = catalog.find(id);
        if (tool.isEmpty()) return notFound(id, ra);
        Optional<Job> found = findJob(id, jobId, request);
        if (found.isEmpty()) return pastRun(tool.get(), jobId, request, model, ra);
        Job job = found.get();
        // read once so a job finishing mid-render cannot show a half-updated page
        boolean running = job.isRunning();
        model.addAttribute("job", job);
        // the stored copy outlives the download token; the token is the fallback if saving the history failed
        if (!running && runs.hasFile(ownerOf(request), jobId)) model.addAttribute("runId", jobId);
        model.addAttribute("running", running);
        model.addAttribute("awaiting", job.awaitingMessage());
        return render(
                model, tool.get(), job.values(), Map.of(), running ? null : job.result(), running ? null : job.error());
    }

    private String pastRun(
            ToolView tool, String runId, HttpServletRequest request, Model model, RedirectAttributes ra) {
        String owner = ownerOf(request);
        Optional<Run> found = runs.find(owner, runId).filter(run -> run.toolId().equals(tool.id()));
        if (found.isEmpty()) {
            ra.addFlashAttribute("flash", "Run not found or expired.");
            ra.addAttribute("id", tool.id());
            return "redirect:/tools/{id}";
        }
        Run run = found.get();
        model.addAttribute("runId", run.id());
        return render(model, tool, run.values(), Map.of(), run.result(), run.error());
    }

    @GetMapping("/runs")
    public String history(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "tool", required = false) String toolId,
            @RequestParam(required = false) String status,
            HttpServletRequest request,
            Model model) {
        int current = Math.max(page, 1);
        // one extra row tells whether there is an older page
        String owner = ownerOf(request);
        String toolFilter = toolId == null || toolId.isBlank() ? null : toolId;
        JobStatus statusFilter = Arrays.stream(JobStatus.values())
                .filter(value -> value.name().equalsIgnoreCase(status))
                .findFirst()
                .orElse(null);
        List<RunSummary> rows =
                runs.list(owner, toolFilter, statusFilter, (current - 1) * RUNS_PER_PAGE, RUNS_PER_PAGE + 1);
        Map<String, String> toolNames = new LinkedHashMap<>();
        catalog.grouped().values().forEach(views -> views.forEach(view -> toolNames.put(view.id(), view.name())));
        model.addAttribute("section", "runs");
        model.addAttribute("toolNames", toolNames);
        model.addAttribute("toolIds", runs.toolIds(owner));
        model.addAttribute("statuses", JobStatus.values());
        model.addAttribute("toolFilter", toolFilter);
        model.addAttribute("statusFilter", statusFilter == null ? null : statusFilter.name());
        model.addAttribute("runs", rows.stream().limit(RUNS_PER_PAGE).toList());
        model.addAttribute("page", current);
        model.addAttribute("hasOlder", rows.size() > RUNS_PER_PAGE);
        return "runs";
    }

    @GetMapping("/runs/{runId}/file")
    public ResponseEntity<byte[]> runFile(@PathVariable String runId, HttpServletRequest request) {
        return runs.file(ownerOf(request), runId)
                .map(ToolController::attachment)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/tools/{id}/jobs/{jobId}/status")
    @ResponseBody
    public ResponseEntity<JobStatusView> status(
            @PathVariable String id, @PathVariable String jobId, HttpServletRequest request) {
        return findJob(id, jobId, request)
                .map(job -> ResponseEntity.ok(
                        new JobStatusView(job.status(), job.elapsedMs(), job.awaitingMessage() != null)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/tools/{id}/jobs/{jobId}/cancel")
    public String cancel(@PathVariable String id, @PathVariable String jobId, HttpServletRequest request) {
        findJob(id, jobId, request).ifPresent(job -> jobs.cancel(job.owner(), job.id()));
        return redirectToJob(id, jobId);
    }

    @PostMapping("/tools/{id}/jobs/{jobId}/continue")
    public String resume(@PathVariable String id, @PathVariable String jobId, HttpServletRequest request) {
        findJob(id, jobId, request).ifPresent(job -> jobs.resume(job.owner(), job.id()));
        return redirectToJob(id, jobId);
    }

    private Optional<Job> findJob(String toolId, String jobId, HttpServletRequest request) {
        return jobs.find(ownerOf(request), jobId).filter(job -> job.toolId().equals(toolId));
    }

    private static String redirectToJob(String id, String jobId) {
        return "redirect:"
                + UriComponentsBuilder.fromPath("/tools/{id}/jobs/{jobId}")
                        .buildAndExpand(id, jobId)
                        .encode()
                        .toUriString();
    }

    public record JobStatusView(JobStatus status, long elapsedMs, boolean awaiting) {}

    @GetMapping("/tools/{id}/download/{token}")
    public ResponseEntity<byte[]> download(
            @PathVariable String id, @PathVariable String token, HttpServletRequest request) {
        ToolFile file = downloads.get(ownerOf(request), token).orElse(null);
        if (file == null) {
            log.warn("Download {} of tool {} not found: it expired, was evicted or the app restarted", token, id);
            return ResponseEntity.notFound().build();
        }
        return attachment(file);
    }

    private static ResponseEntity<byte[]> attachment(ToolFile file) {
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(file.filename(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .contentType(safeMediaType(file.contentType()))
                .contentLength(file.size())
                .body(file.content());
    }

    private String render(
            Model model,
            ToolView tool,
            Map<String, String> values,
            Map<String, String> errors,
            ResultView result,
            String error) {
        model.addAttribute("tool", tool);
        model.addAttribute("values", values);
        model.addAttribute("errors", errors);
        model.addAttribute("result", result);
        model.addAttribute("error", error);
        return tool.template();
    }
}
