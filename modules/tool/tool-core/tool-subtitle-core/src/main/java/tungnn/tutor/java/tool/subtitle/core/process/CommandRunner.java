package tungnn.tutor.java.tool.subtitle.core.process;

import java.time.Duration;
import java.util.List;

public interface CommandRunner {

    CommandResult run(List<String> command, Duration timeout);
}
