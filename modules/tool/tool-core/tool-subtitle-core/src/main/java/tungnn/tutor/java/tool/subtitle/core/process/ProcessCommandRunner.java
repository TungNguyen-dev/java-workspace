package tungnn.tutor.java.tool.subtitle.core.process;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;

public class ProcessCommandRunner implements CommandRunner {

    @Override
    public CommandResult run(List<String> command, Duration timeout) {
        Process process = null;
        try {
            process = new ProcessBuilder(command).start();
            process.getOutputStream().close();

            var running = process;
            Executor executor = Thread::startVirtualThread;
            var stdout = CompletableFuture.supplyAsync(() -> read(running.getInputStream()), executor);
            var stderr = CompletableFuture.supplyAsync(() -> read(running.getErrorStream()), executor);

            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                throw new SubtitleException("Command timed out after " + timeout + ": " + command.getFirst());
            }
            return new CommandResult(process.exitValue(), stdout.join(), stderr.join());
        } catch (IOException e) {
            throw new SubtitleException("Failed to start command: " + command.getFirst(), e);
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new SubtitleException("Interrupted while running: " + command.getFirst(), e);
        }
    }

    private static String read(InputStream in) {
        try (in) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
