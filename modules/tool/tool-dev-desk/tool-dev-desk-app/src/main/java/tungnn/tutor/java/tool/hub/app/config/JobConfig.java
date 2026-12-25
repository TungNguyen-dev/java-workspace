package tungnn.tutor.java.tool.hub.app.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;
import tungnn.tutor.java.tool.hub.app.run.RunStore;
import tungnn.tutor.java.tool.hub.core.job.JobService;
import tungnn.tutor.java.tool.hub.core.view.ResultViewFactory;

@Configuration(proxyBeanMethods = false)
public class JobConfig {
    @Bean(destroyMethod = "shutdown")
    JobService jobService(RunStore runs) {
        return new JobService(runs);
    }

    @Bean
    ResultViewFactory resultViewFactory(JsonMapper json) {
        return new ResultViewFactory(json);
    }
}
