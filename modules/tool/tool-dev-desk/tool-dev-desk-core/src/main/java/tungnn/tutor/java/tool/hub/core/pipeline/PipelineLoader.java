package tungnn.tutor.java.tool.hub.core.pipeline;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

public class PipelineLoader {
    private static final Logger log = LoggerFactory.getLogger(PipelineLoader.class);
    private final JsonMapper mapper = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public List<PipelineDefinition> load(Path directory) {
        var definitions = new ArrayList<PipelineDefinition>();
        for (var file : definitionFiles(directory)) {
            try {
                definitions.add(mapper.readValue(Files.readString(file), PipelineDefinition.class));
            } catch (IOException | RuntimeException e) {
                log.error("Ignoring the invalid pipeline file {}: {}", file, e.getMessage());
            }
        }
        return definitions;
    }

    List<Path> definitionFiles(Path directory) {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (var files = Files.list(directory)) {
            return files.filter(Files::isRegularFile)
                    .filter(file -> file.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            log.error("Unable to list pipeline directory {}", directory, e);
            return List.of();
        }
    }
}
