package tungnn.tutor.java.tool.aihistory.core.aggregate;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import tungnn.tutor.java.tool.aihistory.core.model.HistoryEvent;
import tungnn.tutor.java.tool.aihistory.core.model.ToolKind;
import tungnn.tutor.java.tool.aihistory.core.model.WorkBlock;

public final class WorkBlockBuilder {

    private static final String UNKNOWN_PROJECT = "unknown";
    private static final int PROMPT_LENGTH = 200;

    private final Duration gap;
    private final int maxPrompts;
    private final List<Path> excludes;
    private final Map<String, String> roots = new HashMap<>();

    private final Path home;

    public WorkBlockBuilder(Duration gap, int maxPrompts, List<Path> excludes, Path home) {
        this.home = home;
        this.gap = gap;
        this.maxPrompts = maxPrompts;
        this.excludes = List.copyOf(excludes);
    }

    private record Key(ToolKind tool, String root) {}

    public List<WorkBlock> build(List<HistoryEvent> events) {
        var groups = new LinkedHashMap<Key, List<HistoryEvent>>();
        events.stream()
                .filter(event -> !isExcluded(event.cwd()))
                .sorted(Comparator.comparing(HistoryEvent::timestamp))
                .forEach(event -> groups.computeIfAbsent(
                                new Key(event.tool(), rootOf(event.cwd())), key -> new ArrayList<>())
                        .add(event));

        var blocks = new ArrayList<WorkBlock>();
        groups.forEach((key, group) -> {
            var start = 0;
            for (int i = 1; i <= group.size(); i++) {
                if (i == group.size()
                        || Duration.between(
                                                group.get(i - 1).timestamp(),
                                                group.get(i).timestamp())
                                        .compareTo(gap)
                                > 0) {
                    addBlock(blocks, key, group.subList(start, i));
                    start = i;
                }
            }
        });
        blocks.sort(Comparator.comparing(WorkBlock::start).thenComparing(WorkBlock::project));
        return blocks;
    }

    private void addBlock(List<WorkBlock> blocks, Key key, List<HistoryEvent> events) {
        var models = new LinkedHashSet<String>();
        var prompts = new ArrayList<String>();
        var files = new LinkedHashSet<String>();
        var sessions = new LinkedHashSet<String>();
        String branch = null;
        for (var event : events) {
            if (event.model() != null) {
                models.add(event.model());
            }
            if (event.sessionId() != null) {
                sessions.add(event.sessionId());
            }
            if (event.branch() != null && !event.branch().equals("HEAD")) {
                branch = event.branch();
            }
            if (event.kind() == HistoryEvent.Kind.PROMPT) {
                prompts.add(shorten(event.text()));
            } else if (event.kind() == HistoryEvent.Kind.EDIT && !isExcluded(event.filePath())) {
                var file = relativize(event.filePath(), key.root());
                if (file != null) {
                    files.add(file);
                }
            }
        }
        if (prompts.isEmpty() && files.isEmpty()) {
            return;
        }
        blocks.add(new WorkBlock(
                key.tool(),
                nameOf(key.root()),
                key.root(),
                events.getFirst().timestamp(),
                events.getLast().timestamp(),
                List.copyOf(models),
                branch,
                prompts.size(),
                sample(prompts),
                List.copyOf(files),
                List.copyOf(sessions),
                null));
    }

    private List<String> sample(List<String> prompts) {
        if (prompts.size() <= maxPrompts) {
            return prompts;
        }
        if (maxPrompts == 1) {
            return List.of(prompts.getFirst());
        }
        var sampled = new ArrayList<String>(maxPrompts);
        for (int i = 0; i < maxPrompts; i++) {
            sampled.add(prompts.get(i * (prompts.size() - 1) / (maxPrompts - 1)));
        }
        return sampled;
    }

    private static String shorten(String text) {
        // redact before cutting, otherwise a truncated secret no longer matches its pattern
        var flat = RedactionUtils.redact(Objects.requireNonNullElse(text, ""))
                .replaceAll("\\s+", " ")
                .strip();
        return flat.length() <= PROMPT_LENGTH ? flat : flat.substring(0, PROMPT_LENGTH) + "…";
    }

    private boolean isExcluded(String path) {
        if (path == null) {
            return false;
        }
        try {
            var normalized = Path.of(path).normalize();
            return excludes.stream().anyMatch(normalized::startsWith);
        } catch (InvalidPathException e) {
            return false;
        }
    }

    private String rootOf(String cwd) {
        if (cwd == null || cwd.isBlank()) {
            return "";
        }
        return roots.computeIfAbsent(cwd, WorkBlockBuilder::findRepositoryRoot);
    }

    private static String findRepositoryRoot(String cwd) {
        for (var dir = Path.of(cwd); dir != null; dir = dir.getParent()) {
            if (Files.exists(dir.resolve(".git"))) {
                return dir.toString();
            }
        }
        return cwd;
    }

    private static String nameOf(String root) {
        if (root.isEmpty()) {
            return UNKNOWN_PROJECT;
        }
        var name = Path.of(root).getFileName();
        return name == null ? root : name.toString();
    }

    private String relativize(String filePath, String root) {
        if (filePath == null
                || filePath.startsWith("/tmp/")
                || filePath.startsWith("/private/tmp/")
                // plans and memory notes written by the assistant itself are not work products
                || filePath.startsWith(home.resolve(".claude/plans") + "/")
                || filePath.startsWith(home.resolve(".claude/projects") + "/")) {
            return null;
        }
        if (!root.isEmpty() && filePath.startsWith(root + "/")) {
            return filePath.substring(root.length() + 1);
        }
        return filePath.startsWith(home + "/")
                ? "~" + filePath.substring(home.toString().length())
                : filePath;
    }
}
