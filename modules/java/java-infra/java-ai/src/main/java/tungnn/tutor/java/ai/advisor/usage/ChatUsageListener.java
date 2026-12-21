package tungnn.tutor.java.ai.advisor.usage;

public interface ChatUsageListener {

    void onReply(ChatReply reply);

    void onFailure(ChatReply partial);
}
