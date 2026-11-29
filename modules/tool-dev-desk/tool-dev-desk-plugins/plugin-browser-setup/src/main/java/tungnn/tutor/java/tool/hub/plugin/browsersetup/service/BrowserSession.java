package tungnn.tutor.java.tool.hub.plugin.browsersetup.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.IntStream;
import org.openqa.selenium.WebDriver;
import tungnn.tutor.java.core.lib.multithread.ConcurrentUtils;
import tungnn.tutor.java.selenium.browser.WindowUtils;
import tungnn.tutor.java.selenium.pool.WebDriverPool;
import tungnn.tutor.java.tool.hub.plugin.browsersetup.core.LaunchReport;
import tungnn.tutor.java.tool.hub.plugin.browsersetup.core.WindowBounds;
import tungnn.tutor.java.tool.hub.plugin.browsersetup.utils.WindowLayoutUtils;

public class BrowserSession implements AutoCloseable {

    private static final System.Logger LOGGER = System.getLogger(BrowserSession.class.getName());

    private final WebDriverPool pool;
    private final Optional<WindowBounds> screen;
    private final List<WebDriver> borrowedDrivers = new CopyOnWriteArrayList<>();
    private boolean closed;

    public BrowserSession(WebDriverPool pool) {
        this(pool, Optional.empty());
    }

    public BrowserSession(WebDriverPool pool, Optional<WindowBounds> screen) {
        this.pool = Objects.requireNonNull(pool, "pool must not be null");
        this.screen = Objects.requireNonNull(screen, "screen must not be null");
    }

    public LaunchReport open() {
        var failures = Collections.synchronizedList(new ArrayList<LaunchReport.DriverFailure>());
        var driverIndexes = IntStream.range(0, pool.size()).boxed().toList();

        var opened = ConcurrentUtils.executeConcurrently(driverIndexes, driverIndex -> {
            var driver = borrowDriver(driverIndex, failures);
            driver.ifPresent(d -> arrangeWindow(driverIndex, d));
            return driver.isPresent();
        });

        var openedCount = (int) opened.stream().filter(Boolean::booleanValue).count();
        return new LaunchReport(pool.size(), openedCount, failures);
    }

    private Optional<WebDriver> borrowDriver(int driverIndex, List<LaunchReport.DriverFailure> failures) {
        try {
            var driver = pool.borrowDriver();
            borrowedDrivers.add(driver);
            return Optional.of(driver);
        } catch (Exception e) {
            LOGGER.log(System.Logger.Level.WARNING, "Unable to borrow driver " + driverIndex, e);
            failures.add(new LaunchReport.DriverFailure(driverIndex, e));
            return Optional.empty();
        }
    }

    private void arrangeWindow(int driverIndex, WebDriver driver) {
        screen.ifPresent(bounds -> {
            try {
                var cell = WindowLayoutUtils.grid(bounds, pool.size(), driverIndex);
                WindowUtils.setWindowPosition(driver, cell.x(), cell.y());
                WindowUtils.setWindowSize(driver, cell.width(), cell.height());
            } catch (RuntimeException e) {
                LOGGER.log(System.Logger.Level.WARNING, "Unable to arrange the window of driver " + driverIndex, e);
            }
        });
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        try {
            // The pool only destroys idle objects on close, so borrowed drivers must be returned first or Chrome
            // stays running.
            for (var driver : borrowedDrivers) {
                returnDriverQuietly(driver);
            }
            borrowedDrivers.clear();
        } finally {
            pool.close();
        }
    }

    private void returnDriverQuietly(WebDriver driver) {
        try {
            pool.returnDriver(driver);
        } catch (RuntimeException e) {
            LOGGER.log(System.Logger.Level.WARNING, "Unable to return a driver to the pool", e);
        }
    }
}
