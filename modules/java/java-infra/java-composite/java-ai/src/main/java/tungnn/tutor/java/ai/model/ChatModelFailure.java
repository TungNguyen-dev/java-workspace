package tungnn.tutor.java.ai.model;

import org.springframework.ai.chat.model.ChatResponse;

public final class ChatModelFailure extends RuntimeException {

    private final transient ChatResponse partial;

    public ChatModelFailure(RuntimeException cause, ChatResponse partial) {
        super(cause.getMessage(), cause);
        this.partial = partial;
    }

    public ChatResponse partial() {
        return partial;
    }

    public RuntimeException original() {
        return (RuntimeException) getCause();
    }
}
