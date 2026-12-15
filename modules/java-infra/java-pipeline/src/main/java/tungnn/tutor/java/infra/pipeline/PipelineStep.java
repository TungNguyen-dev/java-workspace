package tungnn.tutor.java.infra.pipeline;

public interface PipelineStep {

    String name();

    void execute(PipelineContext ctx) throws Exception;
}
