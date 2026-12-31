package tungnn.tutor.java.spring.batch.application;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.stereotype.Service;

@Service
public class ImportJobService {

    private final JobOperator jobOperator;
    private final Job importJob;

    public ImportJobService(JobOperator jobOperator, Job importJob) {
        this.jobOperator = jobOperator;
        this.importJob = importJob;
    }

    public JobExecution run() throws Exception {
        JobParameters parameters = new JobParametersBuilder()
                .addLong("startedAt", System.currentTimeMillis())
                .toJobParameters();
        return jobOperator.start(importJob, parameters);
    }
}
