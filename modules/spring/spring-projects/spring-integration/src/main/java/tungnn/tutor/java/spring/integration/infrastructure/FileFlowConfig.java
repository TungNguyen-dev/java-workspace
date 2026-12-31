package tungnn.tutor.java.spring.integration.infrastructure;

import java.io.File;
import java.time.Duration;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.integration.dsl.IntegrationFlow;
import org.springframework.integration.dsl.Pollers;
import org.springframework.integration.file.dsl.Files;

@Configuration
public class FileFlowConfig {

    @Bean
    public IntegrationFlow fileFlow(
            @Value("${demo.input-dir}") File inputDir, @Value("${demo.output-dir}") File outputDir) {
        return IntegrationFlow.from(
                        Files.inboundAdapter(inputDir).patternFilter("*.txt").autoCreateDirectory(true),
                        spec -> spec.poller(Pollers.fixedDelay(Duration.ofMillis(500))))
                .transform(Files.toStringTransformer())
                .<String>filter(text -> !text.isBlank())
                .<String, String>transform(text -> text.toUpperCase(Locale.ROOT))
                .channel("processed")
                .handle(Files.outboundAdapter(outputDir)
                        .autoCreateDirectory(true)
                        .fileNameGenerator(
                                message -> (String) message.getHeaders().get("file_name")))
                .get();
    }
}
