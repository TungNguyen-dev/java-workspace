package tungnn.tutor.java.tool.llm;

import tungnn.tutor.java.ai.advisor.cache.CacheMode;

public enum LlmCacheMode {
    ON,
    OFF,
    REFRESH;

    public static LlmCacheMode parse(String text) {
        return valueOf(CacheMode.parse(text).name());
    }

    public CacheMode toCacheMode() {
        return CacheMode.valueOf(name());
    }
}
