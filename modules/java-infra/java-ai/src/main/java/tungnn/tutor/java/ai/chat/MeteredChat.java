package tungnn.tutor.java.ai.chat;

import tungnn.tutor.java.ai.chat.model.ChatReply;

public interface MeteredChat {
    ChatReply chatWithUsage(String system, String user);
}
