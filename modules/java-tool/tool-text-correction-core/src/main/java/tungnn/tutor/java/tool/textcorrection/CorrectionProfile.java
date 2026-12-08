package tungnn.tutor.java.tool.textcorrection;

public enum CorrectionProfile {
    ZH_OCR("zh", "prompts/ocr-correct-chinese.md"),
    VI_SPELLING("vi", "prompts/spelling-vietnamese.md"),
    EN_SPELLING("en", "prompts/spelling-english.md");

    private final String language;
    private final String promptResource;

    CorrectionProfile(String language, String promptResource) {
        this.language = language;
        this.promptResource = promptResource;
    }

    public String language() {
        return language;
    }

    public String promptResource() {
        return promptResource;
    }
}
