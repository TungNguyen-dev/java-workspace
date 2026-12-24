package tungnn.tutor.java.selenium.pool;

import java.util.Objects;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.IntStream;
import org.openqa.selenium.WebDriver;
import tungnn.tutor.java.foundation.multithread.ConcurrentUtils;

public final class WebDriverPoolUtils {

    private WebDriverPoolUtils() {
        throw new UnsupportedOperationException("Cannot instantiate a utility class");
    }

    public static int openBrowsers(WebDriverPool pool, int count) {
        Objects.requireNonNull(pool, "pool must not be null");
        var opened = new ConcurrentLinkedQueue<WebDriver>();
        var failures = new ConcurrentLinkedQueue<RuntimeException>();
        // Drivers are returned only after all borrows, otherwise one window could be handed out twice
        try {
            ConcurrentUtils.executeConcurrently(
                    IntStream.range(0, count).boxed().toList(), index -> {
                        try {
                            opened.add(pool.borrowDriver());
                        } catch (RuntimeException e) {
                            failures.add(e);
                        }
                        return index;
                    });
        } finally {
            opened.forEach(pool::returnDriver);
        }
        if (opened.isEmpty() && !failures.isEmpty()) {
            throw failures.peek();
        }
        return opened.size();
    }
}
