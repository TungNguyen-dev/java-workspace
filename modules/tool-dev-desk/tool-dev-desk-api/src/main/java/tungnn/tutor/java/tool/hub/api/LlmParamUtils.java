package tungnn.tutor.java.tool.hub.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class LlmParamUtils {
  public static final String PROVIDER = "provider";
  public static final String MODEL = "model";
  public static final String EFFORT = "effort";
  public static final String TEMPERATURE = "temperature";

  private LlmParamUtils() {
    throw new UnsupportedOperationException("Utility class");
  }

  public static String name(String prefix, String field) {
    return prefix == null || prefix.isEmpty() ? field : prefix + "-" + field;
  }

  public static List<ParamSpec> specs(
      String prefix,
      String label,
      boolean required,
      List<String> providers,
      List<String> models,
      List<String> efforts,
      String defaultProvider,
      String defaultModel,
      String group) {
    var specs = new ArrayList<ParamSpec>();
    specs.add(
        new ParamSpec(
            name(prefix, PROVIDER),
            "enum:" + String.join("|", providers),
            required,
            label + " provider",
            defaultProvider,
            null,
            group));
    specs.add(
        new ParamSpec(
            name(prefix, MODEL),
            "enum:" + String.join("|", models),
            required,
            label + " model",
            defaultModel,
            null,
            group));
    specs.add(
        new ParamSpec(
                name(prefix, EFFORT),
                "enum:" + String.join("|", efforts),
                false,
                label + " effort",
                null,
                null,
                group)
            .withMcpHint(
                "Empty = the default of the provider. Only for the models that take an effort."));
    specs.add(
        new ParamSpec(
                name(prefix, TEMPERATURE),
                "number",
                false,
                label + " temperature",
                null,
                null,
                group)
            .withMcpHint("Empty = the default of the provider. Not for the Claude CLI providers."));
    return specs;
  }

  public static String[] values(Map<String, Object> in, String prefix) {
    return new String[] {
      text(in.get(name(prefix, PROVIDER))),
      text(in.get(name(prefix, MODEL))),
      text(in.get(name(prefix, EFFORT))),
      text(in.get(name(prefix, TEMPERATURE)))
    };
  }

  private static String text(Object value) {
    if (value == null) {
      return null;
    }
    var text =
        value instanceof Number n && n.doubleValue() == Math.rint(n.doubleValue())
            ? String.valueOf(n.doubleValue())
            : value.toString();
    return text.isBlank() ? null : text.strip();
  }
}
