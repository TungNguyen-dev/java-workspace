package tungnn.tutor.java.tool.todo;

import java.io.PrintStream;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import tungnn.tutor.java.foundation.cli.ArgsSpec;
import tungnn.tutor.java.foundation.cli.ArgsUtils;
import tungnn.tutor.java.foundation.cli.ParsedArgs;
import tungnn.tutor.java.tool.todo.config.TodoConfig;
import tungnn.tutor.java.tool.todo.core.model.Priority;
import tungnn.tutor.java.tool.todo.core.model.Task;
import tungnn.tutor.java.tool.todo.core.model.TaskRef;
import tungnn.tutor.java.tool.todo.core.query.TaskFilter;
import tungnn.tutor.java.tool.todo.service.NewTask;
import tungnn.tutor.java.tool.todo.service.StaleTaskException;
import tungnn.tutor.java.tool.todo.service.TaskPatch;
import tungnn.tutor.java.tool.todo.service.TaskService;

public final class TodoApp {

    private static final String USAGE = """
        Usage:
          list   [--vault dir] [--status todo|done|all] [--due-before d] [--overdue] [--tag t] [--path p] [--text s]
          add    "<description>" [--vault dir] [--note Inbox.md] [--heading h] [--due d] [--priority p] [--tag t]...
          done   <id> [--vault dir]
          undone <id> [--vault dir]
          edit   <id> [--vault dir] [--text s] [--due d|none] [--priority p|none] [--add-tag t] [--remove-tag t]
          delete <id> [--vault dir] [--with-children]\
        """;

    private static final Map<String, ArgsSpec> COMMANDS = Map.of(
            "list",
            ArgsSpec.builder()
                    .value("vault", "status", "due-before", "tag", "path", "text")
                    .flag("overdue")
                    .build(),
            "add",
            ArgsSpec.builder()
                    .value("vault", "note", "heading", "due", "priority", "tag")
                    .build(),
            "done",
            ArgsSpec.builder().value("vault").build(),
            "undone",
            ArgsSpec.builder().value("vault").build(),
            "edit",
            ArgsSpec.builder()
                    .value("vault", "text", "due", "priority", "add-tag", "remove-tag")
                    .build(),
            "delete",
            ArgsSpec.builder().value("vault").flag("with-children").build());
    private static final ArgsSpec SPEC = ArgsSpec.ofCommands(COMMANDS);

    private TodoApp() {}

    public static void main(String[] args) {
        var code = run(args, System.getenv(), Clock.systemDefaultZone(), System.out, System.err);
        if (code != 0) {
            System.exit(code);
        }
    }

    static int run(String[] args, Map<String, String> env, Clock clock, PrintStream out, PrintStream err) {
        if (args.length == 0 || !COMMANDS.containsKey(args[0])) {
            err.println(USAGE);
            return 2;
        }
        try {
            var parsed = ArgsUtils.parse(args, SPEC);
            var config = TodoConfig.fromEnv(env, parsed.value("vault"));
            var service = new TaskService(config, clock);
            execute(parsed, service, LocalDate.now(clock), out);
            return 0;
        } catch (StaleTaskException | IllegalStateException e) {
            err.println(e.getMessage());
            return 1;
        } catch (IllegalArgumentException e) {
            err.println(e.getMessage());
            err.println(USAGE);
            return 2;
        }
    }

    private static void execute(ParsedArgs args, TaskService service, LocalDate today, PrintStream out) {
        switch (args.command()) {
            case "list" -> {
                var filter = new TaskFilter(
                        args.value("status") == null
                                ? TaskFilter.Scope.OPEN
                                : TaskFilter.Scope.parse(args.value("status")),
                        date(args, "due-before"),
                        args.flag("overdue"),
                        args.value("tag"),
                        args.value("path"),
                        args.value("text"));
                service.list(filter).forEach(task -> out.println(format(task)));
            }
            case "add" -> {
                var request = new NewTask(
                        String.join(" ", args.positionals()),
                        args.value("note"),
                        args.value("heading"),
                        args.value("priority") == null ? Priority.NONE : Priority.parse(args.value("priority")),
                        date(args, "due"),
                        args.values("tag"));
                out.println(service.add(request));
            }
            case "done" -> out.println(service.complete(id(args)));
            case "undone" -> out.println(service.reopen(id(args)));
            case "edit" -> {
                var due = args.value("due");
                var priority = args.value("priority");
                var clearPriority = "none".equalsIgnoreCase(priority);
                var patch = new TaskPatch(
                        args.value("text"),
                        due == null || "none".equalsIgnoreCase(due) ? null : date(args, "due"),
                        "none".equalsIgnoreCase(due),
                        priority == null ? null : clearPriority ? Priority.NONE : Priority.parse(priority),
                        args.values("add-tag"),
                        args.values("remove-tag"));
                if (patch.isEmpty()) {
                    throw new IllegalArgumentException("Nothing to edit: pass at least one option");
                }
                out.println(service.update(id(args), patch));
            }
            case "delete" ->
                out.println("Deleted " + service.delete(id(args), args.flag("with-children")) + " line(s)");
            default -> throw new IllegalArgumentException("Unknown command: " + args.command());
        }
    }

    private static String format(Task task) {
        return "%s  [%c] %s %s %s"
                .formatted(
                        task.ref(),
                        task.symbol(),
                        task.priority() == Priority.NONE
                                ? "-"
                                : task.priority().name().toLowerCase(),
                        task.due() == null ? "----------" : task.due(),
                        task.description())
                .stripTrailing();
    }

    private static LocalDate date(ParsedArgs args, String name) {
        var value = args.value(name);
        try {
            return value == null ? null : LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date for --" + name + ": " + value + " (use yyyy-MM-dd)", e);
        }
    }

    private static TaskRef id(ParsedArgs args) {
        if (args.positionals().size() != 1) {
            throw new IllegalArgumentException("Expected exactly one task id");
        }
        return TaskRef.parse(args.positionals().getFirst());
    }
}
