package tungnn.tutor.java.tool.doctrans.core;

import com.fasterxml.jackson.annotation.JsonIgnore;

public record TranslationContext(
        String domain, String notes, @JsonIgnore TranslationProfile profile) {

    public TranslationContext(String domain, String notes) {
        this(domain, notes, null);
    }

    public static TranslationContext of(TranslationProfile profile) {
        return new TranslationContext(null, null, profile);
    }

    public static TranslationProfile profileOf(TranslationContext context) {
        return context == null ? null : context.profile();
    }

    public static String profileName(TranslationContext context) {
        var profile = profileOf(context);
        return profile == null ? null : profile.name();
    }
}
