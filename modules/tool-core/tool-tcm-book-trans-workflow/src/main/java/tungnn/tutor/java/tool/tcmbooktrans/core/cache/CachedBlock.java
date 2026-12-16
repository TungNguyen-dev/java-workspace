package tungnn.tutor.java.tool.tcmbooktrans.core.cache;

import java.util.List;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.CodeBlock;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Heading;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.ListItem;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.OrderedList;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Paragraph;

public record CachedBlock(Type type, int number, String text, String language, List<List<CachedBlock>> items) {

    public static CachedBlock of(MarkdownBlock block) {
        // Markdown text does not parse back to the same blocks (a "1. text" paragraph becomes a list)
        return switch (block) {
            case Heading h -> new CachedBlock(Type.HEADING, h.level(), h.text(), null, null);
            case Paragraph p -> new CachedBlock(Type.PARAGRAPH, 0, p.text(), null, null);
            case CodeBlock c -> new CachedBlock(Type.CODE, 0, c.code(), c.language(), null);
            case OrderedList l ->
                new CachedBlock(
                        Type.ORDERED_LIST,
                        l.startNumber(),
                        null,
                        null,
                        l.items().stream()
                                .map(item -> item.blocks().stream()
                                        .map(CachedBlock::of)
                                        .toList())
                                .toList());
        };
    }

    public MarkdownBlock toBlock() {
        return switch (type) {
            case HEADING -> new Heading(number, text);
            case PARAGRAPH -> new Paragraph(text);
            case CODE -> new CodeBlock(language, text);
            case ORDERED_LIST ->
                new OrderedList(
                        number,
                        items.stream()
                                .map(item -> new ListItem(
                                        item.stream().map(CachedBlock::toBlock).toList()))
                                .toList());
        };
    }

    public enum Type {
        HEADING,
        PARAGRAPH,
        CODE,
        ORDERED_LIST
    }
}
