package tungnn.tutor.java.ai.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import tungnn.tutor.java.ai.advisor.usage.ChatUsageUtils;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;

class ClaudeCliSessionChatModelTest {

    @TempDir
    Path dir;

    @Test
    void shouldReportTheCostOfEachTurnWhenTheCliReportsTheSessionTotal() throws IOException {
        assumeTrue(!System.getProperty("os.name").toLowerCase().contains("win"));
        var script = dir.resolve("claude-stub.sh");
        Files.writeString(script, """
            #!/bin/sh
            cat >/dev/null
            n=$(cat "%s/n" 2>/dev/null || echo 0); n=$((n+1)); echo $n > "%s/n"
            case $n in 1) c=0.1;; 2) c=0.25;; *) c=0.3;; esac
            echo '{"subtype":"success","is_error":false,"result":"ok","stop_reason":"end_turn","total_cost_usd":'$c'}'
            """.formatted(dir, dir));
        Files.setPosixFilePermissions(script, PosixFilePermissions.fromString("rwxr-xr-x"));
        var options = new ClaudeCliOptions(script.toString(), "opus", null, Duration.ofSeconds(20), dir);

        try (var chat = new ClaudeCliSessionChatModel(options)) {
            var costs = new double[3];
            for (var i = 0; i < 3; i++) {
                costs[i] = ChatUsageUtils.replyOf(chat.call(
                                new Prompt(List.of(new SystemMessage("SYSTEM"), new UserMessage("turn " + i)))))
                        .costUsd();
            }

            assertThat(costs[0]).isEqualTo(0.1);
            assertThat(costs[1]).isCloseTo(0.15, org.assertj.core.data.Offset.offset(1e-9));
            assertThat(costs[2]).isCloseTo(0.05, org.assertj.core.data.Offset.offset(1e-9));
        }
    }
}
