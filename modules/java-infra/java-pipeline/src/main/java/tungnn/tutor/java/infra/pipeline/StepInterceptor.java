package tungnn.tutor.java.infra.pipeline;

@FunctionalInterface
public interface StepInterceptor {

    void around(PipelineStep step, PipelineContext ctx, Invocation next) throws Exception;

    @FunctionalInterface
    interface Invocation {
        void proceed() throws Exception;
    }
}
