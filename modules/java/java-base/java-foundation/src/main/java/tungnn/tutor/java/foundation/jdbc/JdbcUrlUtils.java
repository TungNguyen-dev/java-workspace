package tungnn.tutor.java.foundation.jdbc;

import java.util.regex.Pattern;

final class JdbcUrlUtils {

    private static final Pattern PARAMETER = Pattern.compile("(?i)([?&;]\\s*(?:password|pwd)\\s*=)[^&;]*");
    private static final Pattern AUTHORITY = Pattern.compile("(//[^/:@?;]*:)[^@/]*@");
    private static final Pattern ORACLE = Pattern.compile("(?i)(jdbc:oracle:[a-z]+:[^/@:]*/)[^@]*@");

    private JdbcUrlUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    static String maskPassword(String url) {
        var masked = PARAMETER.matcher(url).replaceAll("$1***");
        masked = AUTHORITY.matcher(masked).replaceAll("$1***@");
        return ORACLE.matcher(masked).replaceAll("$1***@");
    }
}
