package tungnn.tutor.java.spring.batch.interfaces;

import java.util.Map;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import tungnn.tutor.java.spring.batch.application.ImportJobService;

@RestController
public class JobController {

    private final ImportJobService importJobService;

    public JobController(ImportJobService importJobService) {
        this.importJobService = importJobService;
    }

    @PostMapping("/jobs/import")
    public Map<String, Object> run() throws Exception {
        JobExecution execution = importJobService.run();
        return Map.of("id", execution.getId(), "status", execution.getStatus().name());
    }
}
