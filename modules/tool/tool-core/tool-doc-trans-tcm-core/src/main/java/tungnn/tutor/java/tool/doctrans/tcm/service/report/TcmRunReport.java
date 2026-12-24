package tungnn.tutor.java.tool.doctrans.tcm.service.report;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.TranslationEngine;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.GateResult;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.Suspect;
import tungnn.tutor.java.tool.textcorrection.CorrectionFix;

public record TcmRunReport(
        String sourceName,
        LanguageCode targetLanguage,
        Path outputDocx,
        Path finalFile,
        Path runDir,
        Set<StepId> steps,
        String failure,
        List<CorrectionFix> textFixes,
        int translatedSections,
        int failedSections,
        String firstError,
        List<String> skippedRefineSteps,
        List<String> translationWarnings,
        List<Suspect> suspects,
        List<GateResult> gates,
        List<String> llmUsage,
        List<StepReport> stepReports,
        String llmTotal,
        TranslationEngine translateEngine,
        DoseCheckReport doseCheck) {

    public static final String CLAUDE_POLISH_SKIP =
            StepId.REFINE_TRANSLATION.cliName() + ": skipped because the translation uses Claude";

    public static final String CLAUDE_SKILL_SKIP = "skipped because the translation uses the Claude skill";

    private static final String NO_DOSE_CHECK = "no source text to compare with in this run";

    private static final int MAX_FIX_EXAMPLES = 10;
    private static final int MAX_SUSPECTS = 50;

    public TcmRunReport {
        doseCheck = doseCheck == null ? DoseCheckReport.notRun(NO_DOSE_CHECK) : doseCheck;
    }

    public TcmRunReport(
            String sourceName,
            LanguageCode targetLanguage,
            Path outputDocx,
            Path finalFile,
            Path runDir,
            Set<StepId> steps,
            String failure,
            List<CorrectionFix> textFixes,
            int translatedSections,
            int failedSections,
            String firstError,
            List<String> skippedRefineSteps,
            List<String> translationWarnings,
            List<Suspect> suspects,
            List<GateResult> gates,
            List<String> llmUsage,
            List<StepReport> stepReports,
            String llmTotal) {
        this(
                sourceName,
                targetLanguage,
                outputDocx,
                finalFile,
                runDir,
                steps,
                failure,
                textFixes,
                translatedSections,
                failedSections,
                firstError,
                skippedRefineSteps,
                translationWarnings,
                suspects,
                gates,
                llmUsage,
                stepReports,
                llmTotal,
                TranslationEngine.LLM,
                null);
    }

    private static String shorten(String text) {
        var t = text.replaceAll("\\s+", " ").strip();
        return t.length() <= 60 ? t : t.substring(0, 60) + "…";
    }

    public String render() {
        var sb = new StringBuilder();
        sb.append("# Translation report: ").append(sourceName).append("\n\n");
        sb.append("- Target language: ")
                .append(targetLanguage.languageName())
                .append(" (")
                .append(targetLanguage.name())
                .append(")\n");
        sb.append("- Steps: ")
                .append(steps.stream().map(StepId::cliName).collect(Collectors.joining(", ")))
                .append('\n');
        sb.append("- Output: ").append(outputText()).append('\n');
        if (failure != null) {
            sb.append("- Error: ").append(failure).append('\n');
        }
        if (doseCheck.mismatches() > 0) {
            sb.append("- Dose check: ")
                    .append(doseCheck.mismatches())
                    .append(" section(s) have doses that differ from the source (see Dose check below)\n");
        }
        var warnings = warnings();
        if (!warnings.isEmpty()) {
            sb.append("- Warnings: ")
                    .append(warnings.stream().map(GateResult::render).collect(Collectors.joining("; ")))
                    .append(" (the run continued, see the step output file)\n");
        }
        sb.append("- Run folder: ").append(runDir).append('\n');
        if (steps.contains(StepId.TRANSLATE) && translateEngine == TranslationEngine.CLAUDE_SKILL) {
            sb.append("- Translated by: Claude CLI skill (whole document)\n");
        } else if (steps.contains(StepId.TRANSLATE)) {
            sb.append(
                            translateEngine == TranslationEngine.CLAUDE_SESSION
                                    ? "- Sections translated in one Claude CLI session: "
                                    : "- Sections translated by the LLM: ")
                    .append(translatedSections);
            if (failedSections > 0) {
                sb.append(", failed (kept as the original): ")
                        .append(failedSections)
                        .append(" (first error: ")
                        .append(firstError)
                        .append(')');
            }
            sb.append('\n');
        }
        sb.append("- Text corrections: ")
                .append(steps.contains(StepId.CORRECT_TEXT) ? textFixes.size() + " blocks changed" : "step not run")
                .append('\n');
        if (!skippedRefineSteps.isEmpty()) {
            sb.append("- Refine steps skipped or partly failed: ")
                    .append(String.join("; ", skippedRefineSteps))
                    .append('\n');
        }
        if (!translationWarnings.isEmpty()) {
            sb.append("- Translation warnings: ")
                    .append(String.join("; ", translationWarnings))
                    .append('\n');
        }

        sb.append("\n## Quality gates\n\n");
        if (gates.isEmpty()) sb.append("None.\n");
        gates.forEach(g -> sb.append("- ").append(g.render()).append('\n'));

        sb.append("\n## Steps\n\n");
        if (stepReports.isEmpty()) sb.append("None.\n");
        for (var i = 0; i < stepReports.size(); i++) {
            sb.append(stepReports.get(i).render(i + 1)).append('\n');
        }

        sb.append("## Dose check\n\n").append(doseCheck.render()).append('\n');

        sb.append("## LLM usage\n\n");
        if (llmUsage.isEmpty()) sb.append("None.\n");
        llmUsage.forEach(line -> sb.append("- ").append(line).append('\n'));
        if (llmTotal != null) sb.append("- ").append(llmTotal).append('\n');

        sb.append("\n## Text correction examples\n\n");
        if (textFixes.isEmpty()) sb.append("None.\n");
        textFixes.stream()
                .limit(MAX_FIX_EXAMPLES)
                .forEach(f -> sb.append("- #")
                        .append(f.blockIndex())
                        .append(": `")
                        .append(shorten(f.before()))
                        .append("` → `")
                        .append(shorten(f.after()))
                        .append("`\n"));

        sb.append("\n## To verify against the original book\n\n");
        if (suspects.isEmpty()) sb.append("Nothing suspicious detected.\n");
        suspects.stream()
                .limit(MAX_SUSPECTS)
                .forEach(s -> sb.append("- #")
                        .append(s.blockIndex())
                        .append(" ")
                        .append(s.reason())
                        .append(": ")
                        .append(s.excerpt())
                        .append('\n'));
        if (suspects.size() > MAX_SUSPECTS) {
            sb.append("- … and ").append(suspects.size() - MAX_SUSPECTS).append(" more\n");
        }
        return sb.toString();
    }

    public List<GateResult> warnings() {
        return gates.stream().filter(GateResult::warning).toList();
    }

    private String outputText() {
        if (outputDocx != null) {
            return outputDocx.getFileName().toString();
        }
        if (failure != null) {
            return "none (the run failed)";
        }
        return "none (export not selected), last file: " + finalFile.getFileName();
    }
}
