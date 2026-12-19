package tungnn.tutor.java.ai.model;

public final class ChatMetadataKeys {

    public static final String COST_USD = "costUsd";
    public static final String THINKING_TOKENS = "thinkingTokens";
    public static final String CACHE_READ_TOKENS = "cacheReadTokens";

    private ChatMetadataKeys() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }
}
