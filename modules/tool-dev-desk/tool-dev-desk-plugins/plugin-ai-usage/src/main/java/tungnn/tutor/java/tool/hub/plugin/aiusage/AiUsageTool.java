package tungnn.tutor.java.tool.hub.plugin.aiusage;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import org.pf4j.Extension;
import tungnn.tutor.java.ai.config.source.LlmEnvConfig;
import tungnn.tutor.java.ai.usage.UsageService;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.spi.UsageContext;
import tungnn.tutor.java.tool.aiusage.AiUsageArgsUtils;
import tungnn.tutor.java.tool.aiusage.UsageRowUtils;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.PluginClassLoaderUtils;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;

@Extension
public class AiUsageTool implements ToolExtension {

    private final Clock clock;
    private volatile UsageService service;
    private volatile UnaryOperator<String> lookup;

    public AiUsageTool() {
        this(null, null, Clock.systemUTC());
    }

    AiUsageTool(UsageService service, UnaryOperator<String> lookup, Clock clock) {
        this.service = service;
        this.lookup = lookup;
        this.clock = clock;
    }

    @Override
    public void init(ToolContext ctx) {
        if (lookup == null && ctx != null && ctx.dataDir() != null) {
            var dir = ctx.dataDir().toAbsolutePath();
            // The parent is the hub data root, so one llm.properties there serves every plugin
            lookup = LlmEnvConfig.of(dir, dir.getParent()).lookup();
        }
    }

    @Override
    public ToolDescriptor descriptor() {
        return new ToolDescriptor(
                "ai-usage",
                "AI Usage and Cost",
                "Usage, balance and cost of AI provider accounts, read from the provider APIs",
                "ai",
                ToolLayout.TABLE);
    }

    @Override
    public List<ParamSpec> params() {
        var ids = new ArrayList<String>();
        ids.add(AiUsageArgsUtils.ALL);
        ids.addAll(service().providerIds());
        return List.of(
                new ParamSpec("provider", "enum:" + String.join("|", ids), true,
                        "Provider",
                        AiUsageArgsUtils.ALL,
                        AiUsageArgsUtils.configHint(service())),
                new ParamSpec(
                        "days",
                        "number",
                        false,
                        "Days",
                        Integer.toString(AiUsageArgsUtils.DEFAULT_DAYS),
                        "Look back this many days (1-" + UsageQuery.MAX_DAYS + "). Balance is always current."));
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, Object> in) throws ToolException {
        var providers = providers(in.get("provider"));
        var query = query(in.get("days"));
        return PluginClassLoaderUtils.withPluginClassLoader(AiUsageTool.class, () -> {
            var context = new UsageContext(lookup(), UsageContext.DEFAULT_TIMEOUT, clock);
            var report = service().fetch(query, context, providers);
            var rows = UsageRowUtils.toRows(report);
            var summary = UsageRowUtils.summary(report);
            return report.hasErrors() ? ToolResult.incomplete(rows, summary) : new ToolResult(true, rows, summary);
        });
    }

    private Set<String> providers(Object value) throws ToolException {
        try {
            return AiUsageArgsUtils.providers(value, service());
        } catch (IllegalArgumentException e) {
            throw new ToolException(e.getMessage(), e);
        }
    }

    private UsageQuery query(Object value) throws ToolException {
        try {
            return AiUsageArgsUtils.query(value, clock);
        } catch (IllegalArgumentException e) {
            throw new ToolException(e.getMessage(), e);
        }
    }

    private UsageService service() {
        var current = service;
        if (current == null) {
            synchronized (this) {
                current = service;
                if (current == null) {
                    current = UsageService.loadInstalled();
                    service = current;
                }
            }
        }
        return current;
    }

    private UnaryOperator<String> lookup() {
        var current = lookup;
        if (current == null) {
            current = LlmEnvConfig.of(new Path[0]).lookup();
            lookup = current;
        }
        return current;
    }
}
