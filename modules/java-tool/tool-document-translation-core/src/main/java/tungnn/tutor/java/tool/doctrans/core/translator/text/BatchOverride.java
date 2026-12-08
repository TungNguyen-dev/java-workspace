package tungnn.tutor.java.tool.doctrans.core.translator.text;

public record BatchOverride(Integer maxUnits, Integer maxChars) {

    public static final BatchOverride NONE = new BatchOverride(null, null);

    public BatchPolicy applyTo(BatchPolicy defaults) {
        return new BatchPolicy(
                maxUnits != null ? maxUnits : defaults.maxUnits(),
                maxChars != null ? maxChars : defaults.maxChars());
    }
}
