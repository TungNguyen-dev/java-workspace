package tungnn.tutor.java.tool.llm;

@FunctionalInterface
public interface LlmChat {

    LlmReply reply(String system, String message, String conversation, boolean reset);
}
