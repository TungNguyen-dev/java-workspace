package tungnn.tutor.java.selenium.pool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.WebDriver;

class WebDriverPoolUtilsTest {

    private static final class FakePool implements WebDriverPool {
        private final int available;
        private final AtomicInteger borrowed = new AtomicInteger();
        private final AtomicInteger returned = new AtomicInteger();

        private FakePool(int available) {
            this.available = available;
        }

        @Override
        public WebDriver borrowDriver() {
            if (borrowed.incrementAndGet() > available) {
                throw new IllegalStateException("no browser");
            }
            return (WebDriver) Proxy.newProxyInstance(
                    WebDriver.class.getClassLoader(), new Class<?>[] {WebDriver.class}, (proxy, method, args) -> null);
        }

        @Override
        public void returnDriver(WebDriver driver) {
            returned.incrementAndGet();
        }

        @Override
        public void invalidateDriver(WebDriver driver) {}

        @Override
        public int size() {
            return available;
        }

        @Override
        public void close() {}
    }

    @Test
    void returnsEveryOpenedBrowserToThePool() {
        var pool = new FakePool(3);

        assertEquals(3, WebDriverPoolUtils.openBrowsers(pool, 3));
        assertEquals(3, pool.returned.get());
    }

    @Test
    void keepsTheBrowsersThatDidOpen() {
        var pool = new FakePool(1);

        assertEquals(1, WebDriverPoolUtils.openBrowsers(pool, 3));
        assertEquals(1, pool.returned.get());
    }

    @Test
    void failsWhenNoBrowserOpens() {
        var pool = new FakePool(0);

        assertThrows(IllegalStateException.class, () -> WebDriverPoolUtils.openBrowsers(pool, 2));
    }
}
