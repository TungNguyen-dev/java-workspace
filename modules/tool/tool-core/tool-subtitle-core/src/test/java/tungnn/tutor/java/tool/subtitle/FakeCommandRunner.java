package tungnn.tutor.java.tool.subtitle;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import tungnn.tutor.java.tool.subtitle.core.process.CommandResult;
import tungnn.tutor.java.tool.subtitle.core.process.CommandRunner;

public class FakeCommandRunner implements CommandRunner {

    public final List<List<String>> commands = new ArrayList<>();
    public String audioStreams = "1\n";
    public String subtitleStreams = "";
    public String whisperJson = fixture();
    public String failingProgram;

    @Override
    public CommandResult run(List<String> command, Duration timeout) {
        commands.add(List.copyOf(command));
        var program = command.getFirst();
        if (program.equals(failingProgram)) {
            return new CommandResult(1, "", "boom");
        }
        try {
            switch (program) {
                case "ffprobe" -> {
                    var type = command.get(command.indexOf("-select_streams") + 1);
                    return new CommandResult(0, type.equals("a") ? audioStreams : subtitleStreams, "");
                }
                case "ffmpeg" -> Files.writeString(Path.of(command.getLast()), "media");
                case "whisper-cli" -> {
                    if (whisperJson != null) {
                        var prefix = command.get(command.indexOf("-of") + 1);
                        Files.writeString(Path.of(prefix + ".json"), whisperJson);
                    }
                }
                default -> throw new IllegalStateException("Unexpected program: " + program);
            }
            return new CommandResult(0, "", "");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public List<String> command(String program) {
        return commands.stream()
                .filter(command -> command.getFirst().equals(program))
                .reduce((first, last) -> last)
                .orElseThrow();
    }

    private static String fixture() {
        try (var in = FakeCommandRunner.class.getResourceAsStream("/whisper-output.json")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
