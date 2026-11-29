package tungnn.tutor.java.tool.hub.plugin.browsersetup;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.pf4j.Extension;
import tungnn.tutor.java.selenium.pool.GenericWebDriverPool;
import tungnn.tutor.java.selenium.pool.WebDriverPoolConfig;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.hub.plugin.browsersetup.core.WindowBounds;
import tungnn.tutor.java.tool.hub.plugin.browsersetup.service.BrowserSession;
import tungnn.tutor.java.tool.hub.plugin.browsersetup.utils.ScreenUtils;

@Extension
public class BrowserSetupTool implements ToolExtension {

    private static final int MIN_DRIVERS = 1;
    private static final int MAX_DRIVERS = 16;

    private BrowserSession session;

    @Override
    public ToolDescriptor descriptor() {
        return new ToolDescriptor(
                "browser-setup", "Browser Setup", "Start or stop Chrome WebDriver windows", "selenium", ToolLayout.FORM);
    }

    @Override
    public List<ParamSpec> params() {
        return List.of(
                new ParamSpec("action", "enum:start|stop", true, "Action", "start"),
                new ParamSpec("driverCount", "number", false, "Number of drivers", "4"));
    }

    @Override
    public synchronized ToolResult execute(ToolContext ctx, Map<String, Object> input) throws ToolException {
        var action = String.valueOf(input.get("action"));
        return switch (action) {
            case "start" -> start(input.get("driverCount"));
            case "stop" -> stop();
            default -> ToolResult.fail("Unknown action: " + action);
        };
    }

    @Override
    public synchronized void destroy() {
        closeSession();
    }

    private ToolResult start(Object rawCount) {
        if (session != null) {
            return ToolResult.fail("Browsers are already running; stop them first");
        }
        var count = parseCount(rawCount);
        if (count < MIN_DRIVERS || count > MAX_DRIVERS) {
            return ToolResult.fail("driverCount must be between %d and %d".formatted(MIN_DRIVERS, MAX_DRIVERS));
        }

        var config = WebDriverPoolConfig.fromEnv().withMaxTotal(count);
        var screen = config.headless() ? Optional.<WindowBounds>empty() : ScreenUtils.availableBounds();
        var candidate = new BrowserSession(new GenericWebDriverPool(config), screen);
        var report = candidate.open();
        if (report.opened() == 0) {
            candidate.close();
            var reason = report.failures().stream()
                    .findFirst()
                    .map(f -> f.error().getMessage())
                    .orElse("unknown error");
            return ToolResult.fail("Unable to open any browser: " + reason);
        }

        session = candidate;
        var data = new LinkedHashMap<String, Object>();
        data.put("status", "running");
        data.put("opened", report.opened());
        data.put("requested", report.requested());
        report.failures()
                .forEach(f -> data.put(
                        "driver " + f.driverIndex() + " failure", String.valueOf(f.error().getMessage())));
        return ToolResult.ok(data);
    }

    private ToolResult stop() {
        if (session == null) {
            return new ToolResult(true, Map.of("status", "stopped"), "No browsers running");
        }
        closeSession();
        return new ToolResult(true, Map.of("status", "stopped"), "Browsers stopped");
    }

    private void closeSession() {
        if (session == null) {
            return;
        }
        try {
            session.close();
        } finally {
            session = null;
        }
    }

    private static int parseCount(Object raw) {
        if (raw == null || raw.toString().isBlank()) {
            return 4;
        }
        if (raw instanceof Number n) {
            return n.intValue();
        }
        try {
            return (int) Double.parseDouble(raw.toString().strip());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
