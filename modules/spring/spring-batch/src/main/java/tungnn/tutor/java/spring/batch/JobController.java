package tungnn.tutor.java.spring.batch;

import java.util.Map;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class JobController {

    private final JobOperator jobOperator;
    private final Job importJob;

    public JobController(JobOperator jobOperator, Job importJob) {
        this.jobOperator = jobOperator;
        this.importJob = importJob;
    }

    @PostMapping("/jobs/import")
    public Map<String, Object> run() throws Exception {
        JobParameters parameters = new JobParametersBuilder()
                .addLong("startedAt", System.currentTimeMillis())
                .toJobParameters();
        JobExecution execution = jobOperator.start(importJob, parameters);
        return Map.of("id", execution.getId(), "status", execution.getStatus().name());
    }
}
