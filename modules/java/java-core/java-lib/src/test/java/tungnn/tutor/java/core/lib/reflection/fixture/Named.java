package tungnn.tutor.java.core.lib.reflection.fixture;

public interface Named {

    String PREFIX = "named";

    default String displayName() {
        return PREFIX;
    }

    static Named of() {
        return new Named() {};
    }
}
