package tungnn.tutor.java.foundation.cli;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ParsedArgs {

    private final ArgsSpec spec;
    private final String command;
    private final List<String> positionals;
    private final List<OptionValue> options;

    ParsedArgs(ArgsSpec spec, String command, List<String> positionals, List<OptionValue> options) {
        this.spec = spec;
        this.command = command;
        this.positionals = positionals;
        this.options = options;
    }

    public String command() {
        if (command == null) {
            throw new IllegalStateException("The spec declares no commands");
        }
        return command;
    }

    public List<String> positionals() {
        return positionals;
    }

    public List<OptionValue> options() {
        return options;
    }

    public boolean flag(String name) {
        if (!spec.isFlag(name)) {
            throw new IllegalStateException("Not a declared flag: " + name);
        }
        return present(name);
    }

    public boolean has(String name) {
        if (!spec.declares(name)) {
            throw new IllegalStateException("Not a declared option: " + name);
        }
        return present(name);
    }

    public String value(String name) {
        return value(name, null);
    }

    public String value(String name, String fallback) {
        var all = values(name);
        return all.isEmpty() ? fallback : all.getLast();
    }

    public List<String> values(String name) {
        if (!spec.isValue(name)) {
            throw new IllegalStateException("Not a declared value option: " + name);
        }
        return options.stream()
                .filter(option -> option.name().equals(name))
                .map(OptionValue::value)
                .toList();
    }

    public List<String> list(String name) {
        var value = value(name);
        if (value == null) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::strip)
                .filter(item -> !item.isEmpty())
                .toList();
    }

    public Map<String, String> map(String name) {
        var value = value(name);
        if (value == null) {
            return Map.of();
        }
        var entries = new LinkedHashMap<String, String>();
        for (var item : value.split(",", -1)) {
            var equals = item.indexOf('=');
            var key = equals < 0 ? "" : item.substring(0, equals).strip();
            if (key.isEmpty()) {
                throw new IllegalArgumentException("Invalid value for --" + name + ": expected key=value[,key=value]");
            }
            if (entries.put(key, item.substring(equals + 1).strip()) != null) {
                throw new IllegalArgumentException("Duplicate key '" + key + "' in --" + name);
            }
        }
        return Collections.unmodifiableMap(entries);
    }

    private boolean present(String name) {
        return options.stream().anyMatch(option -> option.name().equals(name));
    }

    public record OptionValue(String name, String value) {}
}
