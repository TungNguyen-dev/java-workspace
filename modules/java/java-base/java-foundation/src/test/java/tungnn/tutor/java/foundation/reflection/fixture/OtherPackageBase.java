package tungnn.tutor.java.foundation.reflection.fixture;

public class OtherPackageBase {

    public static final String BASE_CONSTANT = "base";

    @Marker
    protected String protectedField;

    public String publicField;

    String packageField;

    private String privateField;

    public String baseName() {
        return "base";
    }

    public String overridden() {
        return "base";
    }

    String packageMethod() {
        return "package";
    }

    public static String baseStatic() {
        return "static";
    }
}
