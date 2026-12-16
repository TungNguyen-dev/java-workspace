package tungnn.tutor.java.tool.tcmbooktrans.core;

import java.util.Locale;

public enum Stage {
    INTAKE,
    PREPROCESS,
    TRANSLATE,
    QA,
    PUBLISH;

    public String text() {
        return name().toLowerCase(Locale.ROOT);
    }
}
