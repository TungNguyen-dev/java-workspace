package tungnn.tutor.java.tool.doctrans.tcm.core;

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
