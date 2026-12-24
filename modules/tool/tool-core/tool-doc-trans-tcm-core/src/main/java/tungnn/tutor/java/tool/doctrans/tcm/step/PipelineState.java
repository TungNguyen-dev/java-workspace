package tungnn.tutor.java.tool.doctrans.tcm.step;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.DoseCheckUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.GatePolicy;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.Suspect;
import tungnn.tutor.java.tool.doctrans.tcm.util.StepFilesUtils;
import tungnn.tutor.java.tool.textcorrection.CorrectionFix;

public final class PipelineState {

    private final Path runDir;
    private final String baseName;
    private final LanguageCode target;
    private final Set<StepId> selected;
    private final GatePolicy gatePolicy;
    private final List<String> skipped;
    private final List<Suspect> suspects = new ArrayList<>();
    private MarkdownDocument document;
    private MarkdownDocument chineseSource;
    private Path current;
    private Path docx;
    private List<CorrectionFix> fixes = List.of();
    private MarkdownDocument sourceForCheck;
    private DoseCheckUtils.Result doseCheck;
    private String doseCheckError;
    private Glossary glossary;
    private boolean claudeSkill;

    public PipelineState(
            Path runDir,
            String baseName,
            LanguageCode target,
            Set<StepId> selected,
            GatePolicy gatePolicy,
            List<String> skipped) {
        this.runDir = Objects.requireNonNull(runDir, "runDir must not be null");
        this.baseName = Objects.requireNonNull(baseName, "baseName must not be null");
        this.target = Objects.requireNonNull(target, "target must not be null");
        this.selected = Set.copyOf(selected);
        this.gatePolicy = Objects.requireNonNull(gatePolicy, "gatePolicy must not be null");
        this.skipped = Objects.requireNonNull(skipped, "skipped must not be null");
    }

    public boolean runs(StepId step) {
        return selected.contains(step);
    }

    public boolean needsChinese() {
        return runs(StepId.CORRECT_TEXT) || runs(StepId.REBUILD_STRUCTURE) || runs(StepId.TRANSLATE);
    }

    public Path runDir() {
        return runDir;
    }

    public String baseName() {
        return baseName;
    }

    public LanguageCode target() {
        return target;
    }

    public GatePolicy gatePolicy() {
        return gatePolicy;
    }

    public List<String> skipped() {
        return skipped;
    }

    public MarkdownDocument document() {
        return document;
    }

    public MarkdownDocument chineseSource() {
        return chineseSource;
    }

    public void setChineseSource(MarkdownDocument chineseSource) {
        this.chineseSource = chineseSource;
    }

    public Path current() {
        return current;
    }

    public Path docx() {
        return docx;
    }

    public void setDocx(Path docx) {
        this.docx = docx;
    }

    public boolean claudeSkill() {
        return claudeSkill;
    }

    public void setClaudeSkill(boolean claudeSkill) {
        this.claudeSkill = claudeSkill;
    }

    public Glossary glossary() {
        return glossary;
    }

    public void setGlossary(Glossary glossary) {
        this.glossary = glossary;
    }

    public MarkdownDocument sourceForCheck() {
        return sourceForCheck;
    }

    public void setSourceForCheck(MarkdownDocument sourceForCheck) {
        this.sourceForCheck = sourceForCheck;
    }

    public DoseCheckUtils.Result doseCheck() {
        return doseCheck;
    }

    public void setDoseCheck(DoseCheckUtils.Result doseCheck) {
        this.doseCheck = doseCheck;
    }

    public String doseCheckError() {
        return doseCheckError;
    }

    public void setDoseCheckError(String doseCheckError) {
        this.doseCheckError = doseCheckError;
    }

    public List<Suspect> suspects() {
        return suspects;
    }

    public List<CorrectionFix> fixes() {
        return fixes;
    }

    public void setFixes(List<CorrectionFix> fixes) {
        this.fixes = List.copyOf(fixes);
    }

    public Path writeArtifact(String fileName, String content) throws IOException {
        var path = runDir.resolve(fileName);
        Files.writeString(path, content, StandardCharsets.UTF_8);
        return path;
    }

    public void revertTo(MarkdownDocument previousDocument, Path previousFile) {
        document = previousDocument;
        current = previousFile;
    }

    public void use(MarkdownDocument result, Path file) {
        document = result;
        current = file;
    }

    public Path write(String fileName, MarkdownDocument result) throws IOException {
        var path = StepFilesUtils.write(runDir, fileName, result);
        document = result;
        current = path;
        return path;
    }
}
