package tungnn.tutor.java.spring.scheduling;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableAsync
@EnableScheduling
public class SchedulingConfig {

    @Bean
    public SimpleAsyncTaskExecutor reportExecutor() {
        SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor("report-");
        executor.setVirtualThreads(true);
        return executor;
    }
}
