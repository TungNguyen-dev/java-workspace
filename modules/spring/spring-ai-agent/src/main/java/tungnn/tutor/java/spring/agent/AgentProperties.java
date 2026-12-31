package tungnn.tutor.java.spring.agent;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("agent")
public record AgentProperties(
        @DefaultValue("./target/checkpoints") Path checkpointDir,
        @DefaultValue("3") int maxMatchAttempts) {}
