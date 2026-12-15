package tungnn.tutor.java.tool.hub.core.pipeline;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.tool.hub.api.Experimental;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.hub.core.ToolEntry;
import tungnn.tutor.java.tool.hub.core.ToolRegistry;

@Experimental
public class PipelineTool implements ToolExtension {

    public static final String ID_PREFIX = "pipeline-";

    private static final Logger log = LoggerFactory.getLogger(PipelineTool.class);
    private static final String FILE_PARAM = "file";

    private final PipelineDefinition definition;
    private final ToolRegistry registry;

    public PipelineTool(PipelineDefinition definition, ToolRegistry registry) {
        this.definition = definition;
        this.registry = registry;
    }

    @Override
    public ToolDescriptor descriptor() {
        return new ToolDescriptor(
                ID_PREFIX + definition.id(),
                definition.name(),
                definition.description(),
                definition.category(),
                ToolLayout.FILE);
    }

    @Override
    public List<ParamSpec> params() {
        // built on every call because the plugins behind the steps can be loaded or replaced at any time
        var params = new ArrayList<ParamSpec>();
        params.add(new ParamSpec(FILE_PARAM, "file", true, "Input document", null, flowHint()));
        for (int i = 0; i < definition.steps().size(); i++) {
            var step = definition.steps().get(i);
            var entry = registry.entry(step.toolId()).orElse(null);
            if (entry == null) {
                continue;
            }
            var group = "Step " + (i + 1) + ": " + step.label();
            var stepParams = stepParams(step, entry);
            for (var param : stepParams) {
                var condition = param.visibleWhen() != null && find(stepParams, param.visibleWhen()) != null
                        ? prefix(i) + param.visibleWhen()
                        : null;
                params.add(new ParamSpec(
                        prefix(i) + param.name(),
                        param.type(),
                        param.required(),
                        param.description(),
                        step.params().getOrDefault(param.name(), param.defaultValue()),
                        param.hint(),
                        group,
                        condition,
                        param.mcpHint()));
            }
        }
        return params;
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, Object> input) throws ToolException {
        if (!(input.get(FILE_PARAM) instanceof ToolFile file)) {
            throw new ToolException("Please provide the input document.");
        }
        // Everything that can be checked is checked before the first step spends time or LLM calls
        var entries = resolveEntries();
        var inputs = new ArrayList<Map<String, Object>>();
        for (int i = 0; i < entries.size(); i++) {
            inputs.add(inputOf(i, entries.get(i), input));
        }

        var summary = new ArrayList<String>();
        Object current = file;
        ToolResult result = null;
        for (int i = 0; i < entries.size(); i++) {
            var step = definition.steps().get(i);
            var stepInput = inputs.get(i);
            stepInput.put(step.inputParam(), current);
            long start = System.nanoTime();
            result = run(ctx, i, entries.get(i), stepInput);
            double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
            boolean last = i == entries.size() - 1;
            if (result.incomplete()) {
                // the files are kept for the user, but a failed step must not feed the next one
                summary.add(summaryLine(i, seconds, fileOf(result.data()), result.message(), true));
                if (!last) {
                    summary.add("Pipeline stopped: step %d did not finish.".formatted(i + 1));
                }
                return ToolResult.incomplete(result.data(), String.join("\n", summary));
            }
            var output = fileOf(result.data());
            if (output == null && !last) {
                throw failure(i, "returned no single file to pass to the next step" + detail(result), null);
            }
            current = output != null ? output : result.data();
            summary.add(summaryLine(i, seconds, output, result.message(), last));
        }
        return new ToolResult(true, current, String.join("\n", summary));
    }

    private List<ToolEntry> resolveEntries() throws ToolException {
        var entries = new ArrayList<ToolEntry>();
        for (int i = 0; i < definition.steps().size(); i++) {
            var entry = registry.entry(definition.steps().get(i).toolId());
            if (entry.isEmpty()) {
                throw failure(i, "the tool is not available, check that its plugin is loaded", null);
            }
            entries.add(entry.get());
        }
        return entries;
    }

    private Map<String, Object> inputOf(int index, ToolEntry entry, Map<String, Object> input) throws ToolException {
        var step = definition.steps().get(index);
        var all = entry.extension().params();
        var names = all.stream().map(ParamSpec::name).collect(Collectors.toSet());
        if (!names.contains(step.inputParam())) {
            throw failure(index, "the tool has no parameter '" + step.inputParam() + "'", null);
        }
        for (var name : step.params().keySet()) {
            if (!names.contains(name)) {
                throw failure(index, "the tool has no parameter '" + name + "'", null);
            }
        }
        // a form would silently replace a value it cannot show, so the definition is checked even when overridden
        for (var param : all) {
            var preset = step.params().get(param.name());
            var problem = preset == null ? null : problemOf(param, preset);
            if (problem != null) {
                throw failure(index, "invalid value '%s' for '%s', %s".formatted(preset, param.name(), problem), null);
            }
        }
        var result = new LinkedHashMap<String, Object>();
        var shown = stepParams(step, entry);
        for (var param : shown) {
            if (!isShown(index, param, shown, input)) {
                continue;
            }
            var key = prefix(index) + param.name();
            // a key that is present with a null value is a field the user cleared
            var value = input.containsKey(key)
                    ? input.get(key)
                    : typed(index, param, step.params().getOrDefault(param.name(), param.defaultValue()));
            if (value != null) {
                result.put(param.name(), value);
            } else if (param.required()) {
                throw failure(index, "missing value for '" + param.name() + "'", null);
            }
        }
        return result;
    }

    private boolean isShown(int index, ParamSpec param, List<ParamSpec> siblings, Map<String, Object> input) {
        var condition = param.visibleWhen();
        var controller = condition == null ? null : find(siblings, condition);
        if (controller == null) {
            return true;
        }
        var key = prefix(index) + controller.name();
        var value = input.containsKey(key)
                ? input.get(key)
                : definition.steps().get(index).params().getOrDefault(controller.name(), controller.defaultValue());
        return ParamSpec.matches(condition, value == null && "boolean".equals(typeOf(controller)) ? false : value);
    }

    private static ParamSpec find(List<ParamSpec> params, String condition) {
        var name = ParamSpec.controllerOf(condition);
        return params.stream().filter(p -> p.name().equals(name)).findFirst().orElse(null);
    }

    private Object typed(int index, ParamSpec param, String text) throws ToolException {
        if (text == null || text.isBlank()) {
            return null;
        }
        return switch (typeOf(param)) {
            case "boolean" -> Boolean.valueOf(text.strip());
            case "number" -> {
                try {
                    yield new BigDecimal(text.strip());
                } catch (NumberFormatException e) {
                    throw failure(index, "'" + param.name() + "' must be a number", e);
                }
            }
            default -> text;
        };
    }

    private static String problemOf(ParamSpec param, String value) {
        var type = typeOf(param);
        if (type.startsWith("enum:")) {
            var options = Arrays.stream(
                            param.type().strip().substring("enum:".length()).split("\\|"))
                    .map(String::strip)
                    .filter(option -> !option.isEmpty())
                    .toList();
            return options.contains(value) ? null : "expected one of " + String.join(", ", options);
        }
        return switch (type) {
            case "boolean" -> value.equals("true") || value.equals("false") ? null : "expected true or false";
            case "number" -> {
                try {
                    new BigDecimal(value.strip());
                    yield null;
                } catch (NumberFormatException e) {
                    yield "expected a number";
                }
            }
            case "file", "files", "folder" -> "a file cannot be preset";
            default -> null;
        };
    }

    private static String typeOf(ParamSpec param) {
        return param.type() == null ? "" : param.type().strip().toLowerCase(Locale.ROOT);
    }

    private ToolResult run(ToolContext outer, int index, ToolEntry entry, Map<String, Object> input)
            throws ToolException {
        ToolResult result;
        try {
            result = entry.extension().execute(new StepContext(entry.context(), outer), input);
        } catch (ToolException e) {
            throw failure(index, e.getMessage(), e);
        } catch (RuntimeException | LinkageError e) {
            log.error("Pipeline {} failed at step {}", definition.id(), index + 1, e);
            throw failure(index, e.toString(), e);
        }
        if (result == null) {
            throw failure(index, "the tool returned no result", null);
        }
        if (!result.success()) {
            throw failure(index, result.message() == null ? "the tool reported an error" : result.message(), null);
        }
        return result;
    }

    private record StepContext(ToolContext step, ToolContext outer) implements ToolContext {

        @Override
        public Logger logger() {
            return step.logger();
        }

        @Override
        public Path dataDir() {
            return step.dataDir();
        }

        @Override
        public void awaitContinue(String message) throws InterruptedException {
            outer.awaitContinue(message);
        }
    }

    private ToolException failure(int index, String reason, Throwable cause) {
        var message = "Step %d (%s): %s"
                .formatted(index + 1, definition.steps().get(index).toolId(), reason);
        return new ToolException(message, cause);
    }

    private static List<ParamSpec> stepParams(PipelineStep step, ToolEntry entry) {
        return entry.extension().params().stream()
                .filter(param -> !param.name().equals(step.inputParam()))
                .toList();
    }

    private static ToolFile fileOf(Object data) {
        if (data instanceof ToolFile file) {
            return file;
        }
        if (data instanceof Map<?, ?> map) {
            var files = map.values().stream().filter(ToolFile.class::isInstance).toList();
            return files.size() == 1 ? (ToolFile) files.getFirst() : null;
        }
        return null;
    }

    private String summaryLine(int index, double seconds, ToolFile output, String message, boolean last) {
        var line = new StringBuilder(String.format(
                Locale.ROOT,
                "%d. %s: %.1f s",
                index + 1,
                definition.steps().get(index).label(),
                seconds));
        if (output != null) {
            line.append(", ")
                    .append(output.filename())
                    .append(" (")
                    .append(output.size())
                    .append(" bytes)");
        }
        if (message != null && !message.isBlank()) {
            // only the last report is shown in full, earlier ones are cut to their headline
            line.append('\n')
                    .append(last ? message : message.lines().findFirst().orElse(""));
        }
        return line.toString();
    }

    private static String detail(ToolResult result) {
        return result.message() == null ? "" : ": " + result.message();
    }

    private String flowHint() {
        var missing = definition.steps().stream()
                .map(PipelineStep::toolId)
                .filter(id -> registry.entry(id).isEmpty())
                .toList();
        var flow =
                "Steps: " + definition.steps().stream().map(PipelineStep::label).collect(Collectors.joining(" → "));
        return missing.isEmpty() ? flow : flow + "\nNot available: " + String.join(", ", missing);
    }

    private static String prefix(int index) {
        return "s" + (index + 1) + ".";
    }
}
