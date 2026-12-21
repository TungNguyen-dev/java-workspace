package tungnn.tutor.java.ai.skill;

public class LlmSkillFailure extends RuntimeException {

    private final transient LlmSkillResult partialResult;

    public LlmSkillFailure(String message, LlmSkillResult partialResult, Throwable cause) {
        super(message, cause);
        this.partialResult = partialResult;
    }

    public LlmSkillResult partialResult() {
        return partialResult;
    }
}
