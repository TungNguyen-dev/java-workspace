package tungnn.tutor.java.tool.crawler.output;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class WebClipUtilsTest {

    private static final String TEMPLATE = """
            ---
            title: T
            source:
            tags:
            ---
            # T

            ## References
            """;

    @Test
    void rendersSourceContentAndReference() {
        var result = WebClipUtils.render(TEMPLATE, "T", "https://a.com/x", "body");

        assertThat(result)
                .isEqualTo("""
                ---
                title: T
                source: "https://a.com/x"
                tags:
                ---
                # T

                body

                ## References

                - [T](https://a.com/x)
                """);
    }

    @Test
    void quotesTitlePropertyButKeepsHeadingRaw() {
        var template = "---\ntitle: Web: A\nsource:\n---\n# Web: A\n\n## References\n";

        var result = WebClipUtils.render(template, "Web: A \"x\"\n  b", "u", "body");

        assertThat(result)
                .startsWith("---\ntitle: \"Web: A \\\"x\\\" b\"\nsource: u\n---\n# Web: A\n");
    }

    @Test
    void keepsContentOwnReferencesHeadingBeforeTemplateOne() {
        var result = WebClipUtils.render(TEMPLATE, "T", "u", "a\n## References\nb");

        assertThat(result).contains("a\n## References\nb\n\n## References\n\n- [T](u)");
    }

    @Test
    void keepsBackslashEscapesInContent() {
        var result = WebClipUtils.render(TEMPLATE, "T", "u", "println(\"a\\n\");");

        assertThat(result).contains("println(\"a\\n\");");
    }

    @Test
    void appendsReferencesWhenTemplateHasNone() {
        var result = WebClipUtils.render("# T\n", "T", "u", "body");

        assertThat(result).isEqualTo("# T\nbody\n\n## References\n\n- [T](u)\n");
    }

    @Test
    void noteNameRemovesForbiddenCharacters() {
        assertThat(WebClipUtils.noteName("Foo: Bar/Baz #1 [x]")).isEqualTo("Foo Bar Baz 1 x");
    }

    @Test
    void noteNameKeepsVietnameseAndFallsBack() {
        assertThat(WebClipUtils.noteName("Giới thiệu Java")).isEqualTo("Giới thiệu Java");
        assertThat(WebClipUtils.noteName("::")).isEqualTo("Untitled");
        assertThat(WebClipUtils.noteName(null)).isEqualTo("Untitled");
    }
}
