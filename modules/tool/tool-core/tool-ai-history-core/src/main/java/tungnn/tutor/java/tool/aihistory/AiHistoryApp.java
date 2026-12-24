package tungnn.tutor.java.tool.aihistory;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Pattern;
import tungnn.tutor.java.ai.chat.LlmClientChat;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.config.source.LlmEnvConfig;
import tungnn.tutor.java.tool.aihistory.config.AiHistoryConfig;
import tungnn.tutor.java.tool.aihistory.core.aggregate.TimeWindow;
import tungnn.tutor.java.tool.aihistory.core.model.ToolKind;
import tungnn.tutor.java.tool.aihistory.render.JsonRenderer;
import tungnn.tutor.java.tool.aihistory.render.MarkdownRenderer;
import tungnn.tutor.java.tool.aihistory.service.AiHistoryService;
import tungnn.tutor.java.tool.aihistory.summary.BlockSummarizer;

public final class AiHistoryApp {

    private static final String USAGE = """
        Usage:
          [--date yyyy-MM-dd | --since <HH:mm|yyyy-MM-dd[THH:mm]> [--until ...]]   default: today
          [--tool all|claude|codex|copilot] [--project <substring>]
          [--gap 30m] [--max-prompts 5] [--exclude-cwd dir[,dir]]...
          [--provider p --model m [--effort e] [--temperature t]] [--format markdown|json]\
        """;

    private static final Set<String> OPTIONS = Set.of(
            "date",
            "since",
            "until",
            "tool",
            "project",
            "gap",
            "max-prompts",
            "exclude-cwd",
            "provider",
            "model",
            "effort",
            "temperature",
            "format");
    private static final Pattern DURATION = Pattern.compile("(\\d{1,5})([mh]?)");

    private AiHistoryApp() {}

    public static void main(String[] args) {
        // the console charset is not UTF-8 when the output is piped to another program
        var out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        var err = new PrintStream(System.err, true, StandardCharsets.UTF_8);
        var code = run(args, System.getenv(), Clock.systemDefaultZone(), out, err, spec -> {
            var lookup = LlmEnvConfig.of(Path.of("").toAbsolutePath()).lookup();
            return new LlmClientChat(LlmClientUtils.create(spec, lookup));
        });
        if (code != 0) {
            System.exit(code);
        }
    }

    static int run(
            String[] args,
            Map<String, String> env,
            Clock clock,
            PrintStream out,
            PrintStream err,
            Function<LlmSettings, TextChat> chats) {
        try {
            var options = parse(args);
            var query = new AiHistoryService.Query(
                    TimeWindow.of(single(options, "date"), single(options, "since"), single(options, "until"), clock),
                    tools(single(options, "tool")),
                    single(options, "project"),
                    duration(single(options, "gap")),
                    positive(single(options, "max-prompts")));
            var format = single(options, "format") == null ? "markdown" : single(options, "format");
            if (!format.equals("markdown") && !format.equals("json")) {
                throw new IllegalArgumentException("Unknown format: " + format);
            }
            var spec = LlmSettings.of(
                    single(options, "provider"),
                    single(options, "model"),
                    single(options, "effort"),
                    single(options, "temperature"));
            var config = AiHistoryConfig.fromEnv(env, options.getOrDefault("exclude-cwd", List.of()));

            Consumer<String> warnings = message -> err.println("[WARN] " + message);
            var blocks = new AiHistoryService(config, warnings).scan(query);
            if (spec != null && !blocks.isEmpty()) {
                blocks = summarizer(spec, chats, warnings).summarize(blocks);
            }
            out.println(
                    format.equals("json")
                            ? new JsonRenderer(clock.getZone()).render(blocks)
                            : new MarkdownRenderer(clock.getZone()).render(blocks));
            return 0;
        } catch (IllegalStateException e) {
            err.println(e.getMessage());
            return 1;
        } catch (IllegalArgumentException e) {
            err.println(e.getMessage());
            err.println(USAGE);
            return 2;
        }
    }

    private static BlockSummarizer summarizer(
            LlmSettings spec, Function<LlmSettings, TextChat> chats, Consumer<String> warnings) {
        try {
            return new BlockSummarizer(chats.apply(spec), warnings);
        } catch (RuntimeException e) {
            // a missing key is a setup problem, not a wrong argument
            throw new IllegalStateException(
                    "Cannot create the LLM client for " + spec.model().key() + ": " + e.getMessage(), e);
        }
    }

    private static Map<String, List<String>> parse(String[] args) {
        var options = new HashMap<String, List<String>>();
        for (int i = 0; i < args.length; i += 2) {
            var name = args[i].startsWith("--") ? args[i].substring(2) : "";
            if (!OPTIONS.contains(name)) {
                throw new IllegalArgumentException("Unknown argument: " + args[i]);
            }
            if (i + 1 >= args.length) {
                throw new IllegalArgumentException("Missing value for " + args[i]);
            }
            options.computeIfAbsent(name, key -> new ArrayList<>()).add(args[i + 1]);
        }
        return options;
    }

    private static String single(Map<String, List<String>> options, String name) {
        var values = options.get(name);
        return values == null ? null : values.getLast();
    }

    private static Set<ToolKind> tools(String name) {
        if (name == null || name.equals("all")) {
            return EnumSet.allOf(ToolKind.class);
        }
        for (var tool : ToolKind.values()) {
            if (tool.cliName().equals(name)) {
                return EnumSet.of(tool);
            }
        }
        throw new IllegalArgumentException("Unknown tool: " + name);
    }

    private static Duration duration(String text) {
        if (text == null) {
            return Duration.ofMinutes(30);
        }
        var matcher = DURATION.matcher(text);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Invalid gap, expected for example 30m or 1h: " + text);
        }
        var amount = Long.parseLong(matcher.group(1));
        return matcher.group(2).equals("h") ? Duration.ofHours(amount) : Duration.ofMinutes(amount);
    }

    private static int positive(String text) {
        if (text == null) {
            return 5;
        }
        if (!text.matches("[1-9]\\d{0,3}")) {
            throw new IllegalArgumentException("--max-prompts must be a positive number: " + text);
        }
        return Integer.parseInt(text);
    }
}
