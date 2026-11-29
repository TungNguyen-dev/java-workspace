package tungnn.tutor.java.tool.hub.plugin.browsersetup.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.Point;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import tungnn.tutor.java.selenium.pool.WebDriverPool;
import tungnn.tutor.java.tool.hub.plugin.browsersetup.core.WindowBounds;

class BrowserSessionTest {

    private static final class RecordingPool implements WebDriverPool {
        final int size;
        final List<WebDriver> borrowed = Collections.synchronizedList(new ArrayList<>());
        final List<String> events = Collections.synchronizedList(new ArrayList<>());
        Supplier<WebDriver> driverFactory = () -> mock(WebDriver.class, RETURNS_DEEP_STUBS);
        boolean failOnReturn;

        RecordingPool(int size) {
            this.size = size;
        }

        @Override
        public WebDriver borrowDriver() {
            var driver = driverFactory.get();
            borrowed.add(driver);
            return driver;
        }

        @Override
        public void returnDriver(WebDriver driver) {
            events.add("return");
            if (failOnReturn) {
                throw new IllegalStateException("return failed");
            }
        }

        @Override
        public void invalidateDriver(WebDriver driver) {}

        @Override
        public int size() {
            return size;
        }

        @Override
        public void close() {
            events.add("close");
        }
    }

    @Test
    void opensEveryDriver() {
        var pool = new RecordingPool(2);

        var report = new BrowserSession(pool).open();

        assertThat(pool.borrowed).hasSize(2);
        assertThat(report.failures()).isEmpty();
        assertThat(report.opened()).isEqualTo(2);
        assertThat(report.requested()).isEqualTo(2);
    }

    @Test
    void borrowFailureIsReportedAndOtherDriversStillOpen() {
        var pool = new RecordingPool(2);
        var calls = new AtomicInteger();
        pool.driverFactory = () -> {
            if (calls.getAndIncrement() == 0) {
                throw new IllegalStateException("no chrome");
            }
            return mock(WebDriver.class, RETURNS_DEEP_STUBS);
        };

        var report = new BrowserSession(pool).open();

        assertThat(report.failures()).hasSize(1);
        assertThat(report.opened()).isEqualTo(1);
        assertThat(pool.borrowed).hasSize(1);
    }

    @Test
    void closeReturnsDriversBeforeClosingPool() {
        var pool = new RecordingPool(2);
        var session = new BrowserSession(pool);
        session.open();

        session.close();
        session.close();

        assertThat(pool.events).containsExactly("return", "return", "close");
    }

    @Test
    void closeStillClosesPoolWhenReturningADriverFails() {
        var pool = new RecordingPool(2);
        pool.failOnReturn = true;
        var session = new BrowserSession(pool);
        session.open();

        session.close();

        assertThat(pool.events).containsExactly("return", "return", "close");
    }

    @Test
    void windowsAreTiledAcrossTheScreen() {
        var pool = new RecordingPool(4);
        var screen = Optional.of(new WindowBounds(0, 25, 1440, 875));

        new BrowserSession(pool, screen).open();

        var cells = List.of(
                new WindowBounds(0, 25, 720, 437),
                new WindowBounds(720, 25, 720, 437),
                new WindowBounds(0, 462, 720, 437),
                new WindowBounds(720, 462, 720, 437));
        for (var cell : cells) {
            var matching = pool.borrowed.stream()
                    .filter(d -> {
                        try {
                            verify(d.manage().window()).setPosition(new Point(cell.x(), cell.y()));
                            verify(d.manage().window()).setSize(new Dimension(cell.width(), cell.height()));
                            return true;
                        } catch (AssertionError e) {
                            return false;
                        }
                    })
                    .count();
            assertThat(matching).isEqualTo(1);
        }
    }

    @Test
    void windowArrangementFailureDoesNotCountAsDriverFailure() {
        var pool = new RecordingPool(1);
        pool.driverFactory = () -> {
            var driver = mock(WebDriver.class, RETURNS_DEEP_STUBS);
            when(driver.manage().window()).thenThrow(new WebDriverException("no window"));
            return driver;
        };

        var report = new BrowserSession(pool, Optional.of(new WindowBounds(0, 0, 800, 600))).open();

        assertThat(report.failures()).isEmpty();
        assertThat(report.opened()).isEqualTo(1);
    }
}
