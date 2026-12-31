package tungnn.tutor.java.sample.anthropic.security;

import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

public final class ApiKeySample {

    private static final String API_KEY_ENV = "ANTHROPIC_API_KEY";
    private static final Pattern KEY = Pattern.compile("sk-ant-[A-Za-z0-9_-]+");
    private static final int VISIBLE = 4;

    private ApiKeySample() {}

    // the environment (or a secret manager that fills it) is the only source: no literal, argument or committed file
    public static String load(UnaryOperator<String> env) {
        var key = env.apply(API_KEY_ENV);
        if (key == null || key.isBlank()) {
            throw new IllegalStateException(API_KEY_ENV + " is not set");
        }
        return key;
    }

    public static String mask(String key) {
        // the tail tells keys apart; a short value is hidden completely
        return key.length() < VISIBLE * 4 ? "****" : "****" + key.substring(key.length() - VISIBLE);
    }

    public static String redact(String text) {
        // last line of defence for log and error messages, not a reason to log requests with their headers
        return KEY.matcher(text).replaceAll(match -> mask(match.group()));
    }

    static void main() {
        System.out.println("Using API key " + mask(load(System::getenv)));
    }
}
