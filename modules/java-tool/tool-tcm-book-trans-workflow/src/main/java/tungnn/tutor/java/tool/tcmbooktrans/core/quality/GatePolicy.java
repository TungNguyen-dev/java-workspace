package tungnn.tutor.java.tool.tcmbooktrans.core.quality;

public record GatePolicy(
        int minSourceHan,
        double minTextCorrectHanRetention,
        double minStructureSourceHanRetention,
        int maxFailedSections,
        double minBlockRatio,
        double maxBlockRatio,
        double maxUntranslatedRatio,
        int maxFormatTargetLlmFailures,
        int maxDoseMismatches) {

    public static GatePolicy defaults() {
        return new GatePolicy(1, 0.95, 0.80, 0, 0.8, 1.25, 0.05, 0, 0);
    }
}
