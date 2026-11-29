package tungnn.tutor.java.infra.document.adapter.markdown;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Heading;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownOutline;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownSection;

public final class MarkdownSectionUtils {

    private MarkdownSectionUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    @FunctionalInterface
    public interface SectionReplacer {
        List<MarkdownBlock> replace(MarkdownSection parent, MarkdownSection section);
    }

    public static MarkdownOutline outline(MarkdownDocument doc) {
        var preamble = new ArrayList<MarkdownBlock>();
        var roots = new ArrayList<Builder>();
        var stack = new ArrayDeque<Builder>();
        for (var block : doc.blocks()) {
            if (block instanceof Heading heading) {
                while (!stack.isEmpty() && stack.peek().heading.level() >= heading.level()) {
                    stack.pop();
                }
                var builder = new Builder(heading);
                if (stack.isEmpty()) {
                    roots.add(builder);
                } else {
                    stack.peek().children.add(builder);
                }
                stack.push(builder);
            } else if (stack.isEmpty()) {
                preamble.add(block);
            } else {
                stack.peek().content.add(block);
            }
        }
        return new MarkdownOutline(preamble, roots.stream().map(Builder::build).toList());
    }

    public static List<MarkdownSection> sections(MarkdownDocument doc, int level) {
        checkLevel(level);
        var out = new ArrayList<MarkdownSection>();
        collect(outline(doc).sections(), level, out);
        return out;
    }

    public static Optional<MarkdownSection> findSection(MarkdownDocument doc, int level, String title) {
        var match = titled(level, title);
        return sections(doc, level).stream().filter(match).findFirst();
    }

    public static MarkdownDocument replaceSections(
            MarkdownDocument doc, Predicate<MarkdownSection> match, SectionReplacer replacer) {
        var outline = outline(doc);
        var out = new ArrayList<>(outline.preamble());
        for (var section : outline.sections()) {
            replaceInto(null, section, match, replacer, out);
        }
        return new MarkdownDocument(out);
    }

    public static MarkdownDocument removeSections(MarkdownDocument doc, Predicate<MarkdownSection> match) {
        return replaceSections(doc, match, (parent, section) -> List.of());
    }

    public static Predicate<MarkdownSection> titled(int level, String title) {
        checkLevel(level);
        var wanted = MarkdownTransformUtils.normalizeTitle(title);
        return section -> section.level() == level
                && MarkdownTransformUtils.normalizeTitle(section.title()).equalsIgnoreCase(wanted);
    }

    public static Predicate<MarkdownSection> titledAny(int level, Set<String> titles) {
        checkLevel(level);
        var wanted = titles.stream().map(MarkdownTransformUtils::normalizeTitle).collect(Collectors.toSet());
        return section ->
                section.level() == level && wanted.contains(MarkdownTransformUtils.normalizeTitle(section.title()));
    }

    private static void replaceInto(
            MarkdownSection parent,
            MarkdownSection section,
            Predicate<MarkdownSection> match,
            SectionReplacer replacer,
            List<MarkdownBlock> out) {
        if (match.test(section)) {
            out.addAll(replacer.replace(parent, section));
            return;
        }
        out.add(section.heading());
        out.addAll(section.content());
        for (var child : section.children()) {
            replaceInto(section, child, match, replacer, out);
        }
    }

    private static void collect(List<MarkdownSection> sections, int level, List<MarkdownSection> out) {
        for (var section : sections) {
            if (section.level() == level) {
                out.add(section);
            }
            collect(section.children(), level, out);
        }
    }

    private static void checkLevel(int level) {
        if (level < 1 || level > 6) {
            throw new IllegalArgumentException("level must be 1..6");
        }
    }

    private static final class Builder {
        private final Heading heading;
        private final List<MarkdownBlock> content = new ArrayList<>();
        private final List<Builder> children = new ArrayList<>();

        private Builder(Heading heading) {
            this.heading = heading;
        }

        private MarkdownSection build() {
            return new MarkdownSection(
                    heading, content, children.stream().map(Builder::build).toList());
        }
    }
}
