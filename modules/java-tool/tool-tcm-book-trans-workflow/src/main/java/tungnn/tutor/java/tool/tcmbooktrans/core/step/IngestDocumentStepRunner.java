package tungnn.tutor.java.tool.tcmbooktrans.core.step;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import tungnn.tutor.java.tool.tcmbooktrans.core.ErrorUtils;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.QualityGateUtils;

public final class IngestDocumentStepRunner implements StepRunner {

    public static final String COPY_NAME = "00_source";

    private final Path source;

    public IngestDocumentStepRunner(Path source) {
        this.source = source;
    }

    public static Path copyOf(Path runDir, Path source) {
        var fileName = source.getFileName().toString();
        var dot = fileName.lastIndexOf('.');
        return runDir.resolve(COPY_NAME + (dot < 0 ? "" : fileName.substring(dot)));
    }

    @Override
    public Step step() {
        return Step.INGEST_DOCUMENT;
    }

    @Override
    public String description(PipelineState state) {
        return "Copying " + source.getFileName() + " into the run folder";
    }

    @Override
    public StepOutcome run(PipelineState state) {
        var fileName = source.getFileName().toString();
        var target = copyOf(state.runDir(), source);
        try {
            Files.copy(source, target);
        } catch (IOException | RuntimeException e) {
            // the copy is only a record of the input, so a failure must not stop the run
            return new StepOutcome(
                    QualityGateUtils.ingestFailed(ErrorUtils.describe(e)),
                    state.document(),
                    null,
                    List.of("Source: " + fileName));
        }
        return new StepOutcome(
                QualityGateUtils.ingest(target.getFileName().toString()),
                state.document(),
                target,
                List.of("Source: " + fileName));
    }
}
