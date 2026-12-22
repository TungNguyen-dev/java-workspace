package tungnn.tutor.java.ai.advisor;

import org.springframework.core.Ordered;

public final class AdvisorOrder {

    public static final int CACHE = Ordered.HIGHEST_PRECEDENCE + 100;
    public static final int USAGE = Ordered.HIGHEST_PRECEDENCE + 200;
    public static final int TIMING = Ordered.LOWEST_PRECEDENCE - 100;

    private AdvisorOrder() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }
}
