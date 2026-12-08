package tungnn.tutor.java.tool.doctrans.core;

public record TranslationError(String code, String message) {

    public static TranslationError of(TranslationErrorCode errorCode, String message) {
        return new TranslationError(
                errorCode.code(), message == null || message.isBlank() ? errorCode.defaultMessage() : message);
    }
}
