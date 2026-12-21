package tungnn.tutor.java.tool.aihistory.service;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import tungnn.tutor.java.tool.aihistory.config.AiHistoryConfig;
import tungnn.tutor.java.tool.aihistory.core.aggregate.TimeWindow;
import tungnn.tutor.java.tool.aihistory.core.aggregate.WorkBlockBuilder;
import tungnn.tutor.java.tool.aihistory.core.model.ToolKind;
import tungnn.tutor.java.tool.aihistory.core.model.WorkBlock;
import tungnn.tutor.java.tool.aihistory.core.source.ClaudeCodeSource;
import tungnn.tutor.java.tool.aihistory.core.source.CodexSource;
import tungnn.tutor.java.tool.aihistory.core.source.CopilotJetBrainsSource;
import tungnn.tutor.java.tool.aihistory.core.source.CopilotVsCodeSource;
import tungnn.tutor.java.tool.aihistory.core.source.HistorySource;

public final class AiHistoryService {

    public record Query(TimeWindow window, Set<ToolKind> tools, String project, Duration gap, int maxPrompts) {}

    private final AiHistoryConfig config;
    private final List<HistorySource> sources;

    public AiHistoryService(AiHistoryConfig config, Consumer<String> warnings) {
        this.config = config;
        this.sources = List.of(
                new ClaudeCodeSource(config.claudeDir(), warnings),
                new CodexSource(config.codexDir(), warnings),
                new CopilotVsCodeSource(config.vsCodeDir(), warnings),
                new CopilotJetBrainsSource(config.copilotDir(), warnings));
    }

    public List<WorkBlock> scan(Query query) {
        var events = sources.stream()
                .filter(source -> query.tools().contains(source.kind()))
                .flatMap(source -> source.read(query.window()).stream())
                .toList();
        var builder = new WorkBlockBuilder(query.gap(), query.maxPrompts(), config.excludes(), config.home());
        var blocks = builder.build(events);
        if (query.project() == null) {
            return blocks;
        }
        var wanted = query.project().toLowerCase(Locale.ROOT);
        return blocks.stream()
                .filter(block -> block.projectPath().toLowerCase(Locale.ROOT).contains(wanted))
                .toList();
    }
}
