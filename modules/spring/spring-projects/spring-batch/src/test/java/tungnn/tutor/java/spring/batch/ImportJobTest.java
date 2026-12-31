package tungnn.tutor.java.spring.batch;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tungnn.tutor.java.spring.batch.interfaces.JobController;

@SpringBootTest
@Testcontainers
class ImportJobTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Autowired
    JobController controller;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void importsAdultsSkipsBadRowsAndRecordsTheExecution() throws Exception {
        assertThat(controller.run()).containsEntry("status", "COMPLETED");

        assertThat(jdbc.queryForList("select name from person order by name", String.class))
                .containsExactly("ANN", "DAVE");
        assertThat(jdbc.queryForObject("select count(*) from batch_job_execution", Integer.class))
                .isEqualTo(1);
    }
}
