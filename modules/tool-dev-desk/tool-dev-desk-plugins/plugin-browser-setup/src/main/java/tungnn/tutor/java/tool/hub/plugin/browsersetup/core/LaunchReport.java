package tungnn.tutor.java.tool.hub.plugin.browsersetup.core;

import java.util.List;

public record LaunchReport(int requested, int opened, List<DriverFailure> failures) {

    public LaunchReport {
        failures = List.copyOf(failures);
    }

    public record DriverFailure(int driverIndex, Throwable error) {}
}
