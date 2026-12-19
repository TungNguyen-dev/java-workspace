package tungnn.tutor.java.tool.doctrans.tcm.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import tungnn.tutor.java.ai.advisor.cache.CacheMode;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.QualityGateException;
import tungnn.tutor.java.tool.doctrans.tcm.service.report.TcmRunReport;
import tungnn.tutor.java.tool.doctrans.tcm.util.ErrorUtils;

public final class RunFailureUtils {

    private RunFailureUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static String cacheHint(TcmTranslationRequest request, Throwable error) {
        var cachedAnswers = request.cacheMode() == CacheMode.ON
                && request.steps().stream().anyMatch(step -> TcmTranslators.cachesLlmAnswers(request, step));
        return cachedAnswers && error instanceof QualityGateException
                ? ". A rerun reuses the cached LLM answers; choose cache mode refresh (--cache refresh) to ask the"
                        + " LLM again"
                : "";
    }

    public static TcmRunException setupFailure(TcmTranslationRequest request, Path runDir, Throwable error) {
        var rendered = "# Translation report: %s%n%n- Error: %s%n- Run folder: %s%n"
                .formatted(request.source().getFileName(), ErrorUtils.describe(error), runDir);
        try {
            Files.writeString(runDir.resolve("report.md"), rendered, StandardCharsets.UTF_8);
        } catch (IOException e) {
            error.addSuppressed(e);
        }
        return new TcmRunException(error, runDir, rendered);
    }

    public static String writeFailureReport(TcmRunReport report, Throwable failure) {
        var rendered = report.render();
        try {
            Files.writeString(report.runDir().resolve("report.md"), rendered, StandardCharsets.UTF_8);
        } catch (IOException e) {
            failure.addSuppressed(e);
        }
        return rendered;
    }
}
