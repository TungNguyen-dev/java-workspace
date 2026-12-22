package tungnn.tutor.java.tool.hub.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class LlmParamUtils {
    public static final String PROVIDER = "provider";
    public static final String MODEL = "model";
    public static final String EFFORT = "effort";
    public static final String TEMPERATURE = "temperature";
    public static final String ENV_DEFAULT_PREFIX = "DEV_DESK_DEFAULT";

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
            Map<String, List<String>> modelsByProvider,
            Map<String, List<String>> effortsByModel,
            String defaultProvider,
            String defaultModel,
            String group) {
        var providers = List.copyOf(modelsByProvider.keySet());
        var models = union(modelsByProvider);
        var efforts = union(effortsByModel);
        var specs = new ArrayList<ParamSpec>();
        specs.add(new ParamSpec(
                name(prefix, PROVIDER),
                "enum:" + String.join("|", providers),
                required,
                label + " provider",
                defaultProvider,
                null,
                group));
        specs.add(new ParamSpec(
                        name(prefix, MODEL),
                        "enum:" + String.join("|", models),
                        required,
                        label + " model",
                        defaultModel,
                        null,
                        group)
                .withOptionsBy(name(prefix, PROVIDER), modelsByProvider));
        specs.add(new ParamSpec(
                        name(prefix, EFFORT),
                        "enum:" + String.join("|", efforts),
                        false,
                        label + " effort",
                        null,
                        null,
                        group)
                .withOptionsBy(name(prefix, MODEL), effortsByModel)
                .withMcpHint("Empty = the default of the provider. Only for the models that take an effort."));
        specs.add(new ParamSpec(name(prefix, TEMPERATURE), "number", false, label + " temperature", null, null, group)
                .withMcpHint("Empty = the default of the provider. Not for the Claude CLI providers."));
        return specs;
    }

    private static List<String> union(Map<String, List<String>> options) {
        return options.values().stream().flatMap(List::stream).distinct().toList();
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
        var text = value instanceof Number n && n.doubleValue() == Math.rint(n.doubleValue())
                ? String.valueOf(n.doubleValue())
                : value.toString();
        return text.isBlank() ? null : text.strip();
    }
}
