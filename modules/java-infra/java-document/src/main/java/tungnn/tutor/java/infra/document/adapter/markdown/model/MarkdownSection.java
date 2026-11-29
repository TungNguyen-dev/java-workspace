package tungnn.tutor.java.infra.document.adapter.markdown.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Heading;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;

public record MarkdownSection(Heading heading, List<MarkdownBlock> content, List<MarkdownSection> children)
        implements MarkdownElement {

    public MarkdownSection {
        Objects.requireNonNull(heading, "heading");
        content = content != null ? List.copyOf(content) : List.of();
        children = children != null ? List.copyOf(children) : List.of();
    }

    public int level() {
        return heading.level();
    }

    public String title() {
        return heading.text();
    }

    public List<MarkdownBlock> blocks() {
        var out = new ArrayList<MarkdownBlock>();
        out.add(heading);
        out.addAll(content);
        for (var child : children) {
            out.addAll(child.blocks());
        }
        return out;
    }

    @Override
    public String toMarkdown() {
        return new MarkdownDocument(blocks()).toMarkdown();
    }
}
