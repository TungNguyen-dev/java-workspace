package tungnn.tutor.java.tool.hub.plugin.aiusage;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import org.pf4j.Extension;
import tungnn.tutor.java.tool.aiusage.AiUsageArgsUtils;
import tungnn.tutor.java.tool.aiusage.AiUsageService;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.PluginClassLoaderUtils;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.llm.LlmEnv;

@Extension
public class AiUsageTool implements ToolExtension {

    private final Clock clock;
    private volatile AiUsageService service;
    private volatile UnaryOperator<String> lookup;

    public AiUsageTool() {
        this(null, null, Clock.systemUTC());
    }

    AiUsageTool(AiUsageService service, UnaryOperator<String> lookup, Clock clock) {
        this.service = service;
        this.lookup = lookup;
        this.clock = clock;
    }

    @Override
    public void init(ToolContext ctx) {
        if (lookup == null && ctx != null && ctx.dataDir() != null) {
            var dir = ctx.dataDir().toAbsolutePath();
            // The parent is the hub data root, so one llm.properties there serves every plugin
            lookup = LlmEnv.of(dir, dir.getParent()).lookup();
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
                new ParamSpec(
                        "provider",
                        "enum:" + String.join("|", ids),
                        true,
                        "Provider",
                        AiUsageArgsUtils.ALL,
                        service().configHint()),
                new ParamSpec(
                        "days",
                        "number",
                        false,
                        "Days",
                        Integer.toString(AiUsageArgsUtils.DEFAULT_DAYS),
                        "Look back this many days (1-" + AiUsageService.MAX_DAYS + "). Balance is always current."));
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, Object> in) throws ToolException {
        var request = request(in);
        return PluginClassLoaderUtils.withPluginClassLoader(AiUsageTool.class, () -> {
            var result = service().fetch(request, lookup(), clock);
            return result.hasErrors()
                    ? ToolResult.incomplete(result.rows(), result.summary())
                    : new ToolResult(true, result.rows(), result.summary());
        });
    }

    private AiUsageService.Request request(Map<String, Object> in) throws ToolException {
        try {
            return service().request(in.get("provider"), in.get("days"), clock);
        } catch (IllegalArgumentException e) {
            throw new ToolException(e.getMessage(), e);
        }
    }

    private AiUsageService service() {
        var current = service;
        if (current == null) {
            synchronized (this) {
                current = service;
                if (current == null) {
                    current = AiUsageService.installed();
                    service = current;
                }
            }
        }
        return current;
    }

    private UnaryOperator<String> lookup() {
        var current = lookup;
        if (current == null) {
            current = LlmEnv.of().lookup();
            lookup = current;
        }
        return current;
    }
}
