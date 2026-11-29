package tungnn.tutor.java.infra.document.adapter.markdown;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Heading;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Paragraph;

class MarkdownSectionUtilsTest {

    private static final String SOURCE = """
        intro

        # A

        a-body

        ## A1

        a1-body

        ### A1x

        a1x-body

        ## A2

        a2-body

        # B

        b-body
        """;

    @Test
    void shouldBuildNestedOutlineWithPreamble() {
        var outline = MarkdownSectionUtils.outline(MarkdownDocumentUtils.parse(SOURCE));

        assertEquals(List.of(new Paragraph("intro")), outline.preamble());
        assertEquals(2, outline.sections().size());
        var a = outline.sections().get(0);
        assertEquals("A", a.title());
        assertEquals(List.of(new Paragraph("a-body")), a.content());
        assertEquals(2, a.children().size());
        assertEquals("A1x", a.children().get(0).children().get(0).title());
    }

    @Test
    void shouldRoundTripOutlineToTheSameDocument() {
        var doc = MarkdownDocumentUtils.parse(SOURCE + "\n```\n# not a heading\n```\n");

        assertEquals(doc, MarkdownSectionUtils.outline(doc).toDocument());
    }

    @Test
    void shouldNestSkippedLevelsUnderTheClosestShallowerHeading() {
        var doc = MarkdownDocumentUtils.parse("# A\n\n### C\n\nc\n\n## B\n\nb\n");

        var a = MarkdownSectionUtils.outline(doc).sections().getFirst();

        assertEquals(
                List.of("C", "B"), a.children().stream().map(s -> s.title()).toList());
    }

    @Test
    void shouldListSectionsOfALevelAcrossBranches() {
        var doc = MarkdownDocumentUtils.parse(SOURCE);

        var titles = MarkdownSectionUtils.sections(doc, 2).stream()
                .map(s -> s.title())
                .toList();

        assertEquals(List.of("A1", "A2"), titles);
    }

    @Test
    void shouldFindSectionIgnoringCaseAndSpacing() {
        var doc = MarkdownDocumentUtils.parse(SOURCE);

        var found = MarkdownSectionUtils.findSection(doc, 2, "  a1 ");

        assertTrue(found.isPresent());
        assertTrue(found.get().toMarkdown().contains("a1x-body"));
        assertTrue(MarkdownSectionUtils.findSection(doc, 1, "A1").isEmpty());
    }

    @Test
    void shouldPassTheParentToTheReplacer() {
        var doc = MarkdownDocumentUtils.parse(SOURCE);
        var parents = new ArrayList<String>();

        MarkdownSectionUtils.replaceSections(doc, MarkdownSectionUtils.titled(2, "A2"), (parent, section) -> {
            parents.add(parent == null ? "" : parent.title());
            return section.blocks();
        });

        assertEquals(List.of("A"), parents);
    }

    @Test
    void shouldRemoveSectionWithItsNestedContent() {
        var doc = MarkdownDocumentUtils.parse(SOURCE);

        var result = MarkdownSectionUtils.removeSections(doc, MarkdownSectionUtils.titledAny(2, Set.of("A1")));

        assertEquals(
                List.of(
                        new Paragraph("intro"),
                        new Heading(1, "A"),
                        new Paragraph("a-body"),
                        new Heading(2, "A2"),
                        new Paragraph("a2-body"),
                        new Heading(1, "B"),
                        new Paragraph("b-body")),
                result.blocks());
    }

    @Test
    void shouldRejectLevelOutsideOneToSix() {
        var doc = MarkdownDocumentUtils.parse(SOURCE);

        assertThrows(IllegalArgumentException.class, () -> MarkdownSectionUtils.sections(doc, 0));
        assertThrows(IllegalArgumentException.class, () -> MarkdownSectionUtils.titled(7, "A"));
    }
}
