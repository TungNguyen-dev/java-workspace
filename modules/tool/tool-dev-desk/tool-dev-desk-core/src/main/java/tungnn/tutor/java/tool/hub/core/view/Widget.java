package tungnn.tutor.java.tool.hub.core.view;

public enum Widget {
    INPUT,
    TEXTAREA,
    NUMBER,
    CHECKBOX,
    SELECT,
    FILE;

    public boolean isText() {
        return this == INPUT || this == TEXTAREA;
    }

    public boolean isOption() {
        return this == SELECT || this == CHECKBOX;
    }
}
