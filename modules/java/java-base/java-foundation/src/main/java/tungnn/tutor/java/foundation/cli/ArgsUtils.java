package tungnn.tutor.java.foundation.cli;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import tungnn.tutor.java.foundation.cli.ParsedArgs.OptionValue;

public final class ArgsUtils {

    private static final String PREFIX = "--";

    private ArgsUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static boolean isHelp(String[] args) {
        return args.length == 1 && (args[0].equals("--help") || args[0].equals("-h"));
    }

    public static ParsedArgs parse(String[] args, ArgsSpec spec) {
        Objects.requireNonNull(args, "args must not be null");
        Objects.requireNonNull(spec, "spec must not be null");
        if (!spec.hasCommands()) {
            return parse(args, 0, null, spec);
        }
        if (args.length == 0) {
            throw new IllegalArgumentException("Missing command");
        }
        var command = args[0];
        var commandSpec = spec.command(command);
        if (commandSpec == null) {
            // An option typed before the command may carry a value, which must not be printed
            throw new IllegalArgumentException(
                    "Unknown command: " + (command.startsWith("-") ? nameOf(command) : command));
        }
        return parse(args, 1, command, commandSpec);
    }

    private static ParsedArgs parse(String[] args, int from, String command, ArgsSpec spec) {
        var positionals = new ArrayList<String>();
        var options = new ArrayList<OptionValue>();
        var optionsEnded = false;
        for (var i = from; i < args.length; i++) {
            var token = args[i];
            if (!optionsEnded && token.equals(PREFIX)) {
                optionsEnded = true;
            } else if (!optionsEnded && token.startsWith("-") && !token.equals("-")) {
                var option = nameOf(token);
                if (!isDeclared(option, spec)) {
                    throw new IllegalArgumentException("Unknown option: " + option);
                }
                var name = option.substring(PREFIX.length());
                var inline = token.length() > option.length() ? token.substring(option.length() + 1) : null;
                if (spec.isFlag(name)) {
                    if (inline != null) {
                        throw new IllegalArgumentException("Option " + option + " does not take a value");
                    }
                    options.add(new OptionValue(name, null));
                } else if (inline != null) {
                    options.add(new OptionValue(name, inline));
                } else {
                    if (i + 1 >= args.length || isOptionOrEnd(args[i + 1], spec)) {
                        throw new IllegalArgumentException("Missing value for " + option);
                    }
                    options.add(new OptionValue(name, args[++i]));
                }
            } else {
                if (!spec.allowsPositional(!options.isEmpty())) {
                    throw unexpected(token, spec);
                }
                positionals.add(token);
            }
        }
        checkRequirements(options, spec);
        return new ParsedArgs(spec, command, List.copyOf(positionals), List.copyOf(options));
    }

    private static String nameOf(String token) {
        var equals = token.indexOf('=');
        return equals < 0 ? token : token.substring(0, equals);
    }

    private static boolean isDeclared(String option, ArgsSpec spec) {
        return option.startsWith(PREFIX) && spec.declares(option.substring(PREFIX.length()));
    }

    private static boolean isOptionOrEnd(String token, ArgsSpec spec) {
        return token.equals(PREFIX) || isDeclared(nameOf(token), spec);
    }

    private static IllegalArgumentException unexpected(String token, ArgsSpec spec) {
        return new IllegalArgumentException(
                "Unexpected argument: " + (spec.isSecret() ? "every value must follow an option" : token));
    }

    private static void checkRequirements(List<OptionValue> options, ArgsSpec spec) {
        var present = options.stream().map(OptionValue::name).toList();
        for (var name : present) {
            for (var parent : spec.parentsOf(name)) {
                if (!present.contains(parent)) {
                    throw new IllegalArgumentException("Option " + PREFIX + name + " needs " + PREFIX + parent);
                }
            }
        }
    }
}
