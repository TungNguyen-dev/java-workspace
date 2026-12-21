package tungnn.tutor.java.ai.skill;

public interface LlmSkillClient {

    LlmSkillResult run(LlmSkillRequest request);

    String model();

    String effort();
}
