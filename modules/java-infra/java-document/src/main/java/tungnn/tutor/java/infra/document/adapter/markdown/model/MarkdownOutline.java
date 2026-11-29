package tungnn.tutor.java.infra.document.adapter.markdown.model;

import java.util.ArrayList;
import java.util.List;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;

public record MarkdownOutline(List<MarkdownBlock> preamble, List<MarkdownSection> sections) {

    public MarkdownOutline {
        preamble = preamble != null ? List.copyOf(preamble) : List.of();
        sections = sections != null ? List.copyOf(sections) : List.of();
    }

    public List<MarkdownBlock> blocks() {
        var out = new ArrayList<>(preamble);
        for (var section : sections) {
            out.addAll(section.blocks());
        }
        return out;
    }

    public MarkdownDocument toDocument() {
        return new MarkdownDocument(blocks());
    }
}
