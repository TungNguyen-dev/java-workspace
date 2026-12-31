package tungnn.tutor.java.foundation.cli;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

public final class ArgsSpec {

    private final Set<String> flags;
    private final Set<String> values;
    private final Predicate<String> dynamicValues;
    private final Map<String, Set<String>> parents;
    private final Map<String, ArgsSpec> commands;
    private final boolean noPositionals;
    private final boolean positionalsFirst;
    private final boolean secret;

    private ArgsSpec(Builder builder, Map<String, ArgsSpec> commands) {
        flags = Set.copyOf(builder.flags);
        values = Set.copyOf(builder.values);
        dynamicValues = builder.dynamicValues;
        var copy = new HashMap<String, Set<String>>();
        builder.parents.forEach((child, names) -> copy.put(child, new LinkedHashSet<>(names)));
        parents = copy;
        this.commands = commands;
        noPositionals = builder.noPositionals;
        positionalsFirst = builder.positionalsFirst;
        secret = builder.secret;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static ArgsSpec ofCommands(Map<String, ArgsSpec> commands) {
        Objects.requireNonNull(commands, "commands must not be null");
        if (commands.isEmpty()) {
            throw new IllegalStateException("At least one command is required");
        }
        if (commands.values().stream().anyMatch(ArgsSpec::hasCommands)) {
            throw new IllegalStateException("Commands cannot be nested");
        }
        return new ArgsSpec(new Builder(), Map.copyOf(commands));
    }

    boolean hasCommands() {
        return !commands.isEmpty();
    }

    ArgsSpec command(String name) {
        return commands.get(name);
    }

    boolean isFlag(String name) {
        return flags.contains(name);
    }

    boolean isValue(String name) {
        return values.contains(name) || (!flags.contains(name) && !name.isEmpty() && dynamicValues.test(name));
    }

    boolean declares(String name) {
        return isFlag(name) || isValue(name);
    }

    Set<String> parentsOf(String name) {
        return parents.getOrDefault(name, Set.of());
    }

    boolean allowsPositional(boolean afterOption) {
        return !noPositionals && !(positionalsFirst && afterOption);
    }

    boolean isSecret() {
        return secret;
    }

    public static final class Builder {

        private final Set<String> flags = new HashSet<>();
        private final Set<String> values = new HashSet<>();
        private final Map<String, Set<String>> parents = new HashMap<>();
        private Predicate<String> dynamicValues = name -> false;
        private boolean noPositionals;
        private boolean positionalsFirst;
        private boolean secret;

        private Builder() {}

        public Builder flag(String... names) {
            Arrays.stream(names).forEach(name -> declare(flags, name));
            return this;
        }

        public Builder value(String... names) {
            return value(Arrays.asList(names));
        }

        public Builder value(Collection<String> names) {
            names.forEach(name -> declare(values, name));
            return this;
        }

        public Builder dynamicValues(Predicate<String> names) {
            dynamicValues = dynamicValues.or(Objects.requireNonNull(names, "names must not be null"));
            return this;
        }

        public Builder requires(String parent, String... children) {
            for (var child : children) {
                parents.computeIfAbsent(child, key -> new LinkedHashSet<>()).add(parent);
            }
            return this;
        }

        public Builder noPositionals() {
            noPositionals = true;
            return this;
        }

        public Builder positionalsFirst() {
            positionalsFirst = true;
            return this;
        }

        public Builder secret() {
            secret = true;
            return this;
        }

        public ArgsSpec build() {
            var spec = new ArgsSpec(this, Map.of());
            parents.forEach((child, names) -> {
                requireDeclared(spec, child);
                names.forEach(parent -> requireDeclared(spec, parent));
            });
            return spec;
        }

        private void declare(Set<String> target, String name) {
            if (name == null || name.isBlank() || name.startsWith("-") || name.contains("=")) {
                throw new IllegalStateException("Invalid option name: " + name);
            }
            if (flags.contains(name) || values.contains(name)) {
                throw new IllegalStateException("Option declared twice: " + name);
            }
            target.add(name);
        }

        private static void requireDeclared(ArgsSpec spec, String name) {
            if (!spec.declares(name)) {
                throw new IllegalStateException("requires names an undeclared option: " + name);
            }
        }
    }
}
