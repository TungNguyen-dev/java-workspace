package tungnn.tutor.java.tool.aiusage;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.usage.UsageService;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.spi.UsageContext;

public final class AiUsageService {

    public static final int MAX_DAYS = UsageQuery.MAX_DAYS;

    public record Request(Set<String> providers, UsageQuery query) {}

    public record Result(List<Map<String, Object>> rows, String summary, boolean hasErrors) {}

    private final UsageService usage;

    public AiUsageService(UsageService usage) {
        this.usage = usage;
    }

    public static AiUsageService installed() {
        return new AiUsageService(UsageService.loadInstalled());
    }

    public List<String> providerIds() {
        return usage.providerIds();
    }

    public String configHint() {
        return AiUsageArgsUtils.configHint(usage);
    }

    public Request request(Object provider, Object days, Clock clock) {
        var providers = AiUsageArgsUtils.providers(provider, usage);
        return new Request(providers, AiUsageArgsUtils.query(days, clock));
    }

    public Result fetch(Request request, UnaryOperator<String> lookup, Clock clock) {
        var context = new UsageContext(lookup, UsageContext.DEFAULT_TIMEOUT, clock);
        var report = usage.fetch(request.query(), context, request.providers());
        return new Result(UsageRowUtils.toRows(report), UsageRowUtils.summary(report), report.hasErrors());
    }
}
