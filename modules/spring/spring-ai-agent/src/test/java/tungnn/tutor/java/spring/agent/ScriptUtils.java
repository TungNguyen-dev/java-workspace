package tungnn.tutor.java.spring.agent;

import org.springframework.ai.agent.test.ScriptedChatModel;

final class ScriptUtils {

    private ScriptUtils() {
        throw new UnsupportedOperationException();
    }

    static void match(ScriptedChatModel model, int dogId) {
        model.reply("{\"dogId\": %d, \"reason\": \"A good fit.\"}".formatted(dogId));
    }

    static void book(ScriptedChatModel model, String adopter) {
        model.replyWithToolCall(
                        "bookPickup", "{\"pickupDate\": \"2099-01-05\", \"adopterName\": \"%s\"}".formatted(adopter))
                .reply("{\"pickupId\": 999, \"dogId\": 8, \"dogName\": \"wrong\"}");
    }
}
