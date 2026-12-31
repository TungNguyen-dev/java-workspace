package tungnn.tutor.java.core.sample.foundation;

import java.util.Arrays;
import tungnn.tutor.java.foundation.string.StringUtils;

public class StringUtilsSample {

    static void main(String[] args) {
        System.out.println("Default if blank: " + StringUtils.defaultIfBlank("   ", "anonymous"));
        System.out.println("Trim to null: " + StringUtils.trimToNull("  \t "));
        System.out.println("Truncate: " + StringUtils.truncate("A rather long sentence", 12, "..."));
        System.out.println("Pad left: " + StringUtils.padLeft("42", 6, '0'));
        System.out.println("Without diacritics: " + StringUtils.removeDiacritics("Đường đi Đà Nẵng"));

        String name = "parseHTTPResponse code";
        System.out.println("Snake case: " + StringUtils.toSnakeCase(name));
        System.out.println("Kebab case: " + StringUtils.toKebabCase(name));
        System.out.println("Camel case: " + StringUtils.toCamelCase(name));

        System.out.println("Join without nulls: " + StringUtils.join(", ", Arrays.asList("a", null, "b")));
        System.out.println("Count of 'an' in 'banana': " + StringUtils.countMatches("banana", "an"));
    }
}
