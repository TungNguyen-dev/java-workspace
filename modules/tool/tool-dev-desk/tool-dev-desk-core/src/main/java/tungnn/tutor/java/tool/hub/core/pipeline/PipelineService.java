package tungnn.tutor.java.tool.hub.core.pipeline;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.tool.hub.core.DefaultToolContext;
import tungnn.tutor.java.tool.hub.core.ToolRegistry;

public class PipelineService {
    private static final Logger log = LoggerFactory.getLogger(PipelineService.class);
    private static final String OWNER_ID = "pipelines";
    private final Path directory;
    private final ToolRegistry registry;
    private final PipelineLoader loader = new PipelineLoader();
    private String loaded;

    public PipelineService(Path dataRoot, ToolRegistry registry) {
        this.directory = dataRoot.resolve(OWNER_ID);
        this.registry = registry;
    }

    public synchronized void reload() {
        loaded = fingerprint();
        registry.unregisterPlugin(OWNER_ID);
        for (var definition : loader.load(directory)) {
            try {
                var context = new DefaultToolContext(LoggerFactory.getLogger("pipeline." + definition.id()), directory);
                registry.register(OWNER_ID, new PipelineTool(definition, registry), context);
                log.info("Loaded pipeline '{}'", definition.id());
            } catch (RuntimeException e) {
                log.error("Unable to register pipeline '{}'", definition.id(), e);
            }
        }
    }

    public synchronized void reloadIfChanged() {
        if (!fingerprint().equals(loaded)) {
            reload();
        }
    }

    private String fingerprint() {
        return loader.definitionFiles(directory).stream()
                .map(PipelineService::stamp)
                .collect(Collectors.joining("\n"));
    }

    private static String stamp(Path file) {
        try {
            return file.getFileName() + ":" + Files.size(file) + ":" + Files.getLastModifiedTime(file);
        } catch (IOException e) {
            return file.getFileName() + ":unreadable";
        }
    }
}
