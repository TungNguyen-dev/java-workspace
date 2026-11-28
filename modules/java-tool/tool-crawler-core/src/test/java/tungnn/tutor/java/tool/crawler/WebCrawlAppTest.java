package tungnn.tutor.java.tool.crawler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class WebCrawlAppTest {

    @Test
    void parseUsesDefaults() {
        var args = WebCrawlApp.parse(new String[] {"https://a.com"});

        assertThat(args.urls()).containsExactly("https://a.com");
        assertThat(args.out()).isEqualTo(Path.of("storage", "tool-crawler-core"));
        assertThat(args.drivers()).isEqualTo(2);
    }

    @Test
    void parseUsesVaultDefaults() {
        var args = WebCrawlApp.parse(new String[] {"https://a.com"});

        assertThat(args.vault()).isFalse();
        assertThat(args.folder()).isEmpty();
        assertThat(args.template()).isEqualTo("Technical/Web Clip");
    }

    @Test
    void parseReadsVaultOptions() {
        var args = WebCrawlApp.parse(
                new String[] {"https://a.com", "--vault", "--folder", "Clips/Web", "--template", "Default"});

        assertThat(args.vault()).isTrue();
        assertThat(args.folder()).isEqualTo("Clips/Web");
        assertThat(args.template()).isEqualTo("Default");
    }

    @Test
    void parseReadsLlmSpecAndDefaultsToNull() {
        assertThat(WebCrawlApp.parse(new String[] {"https://a.com"}).llm()).isNull();
        assertThat(WebCrawlApp.parse(new String[] {"https://a.com", "--llm", "claude-cli:sonnet"})
                        .llm())
                .isEqualTo("claude-cli:sonnet");
    }

    @Test
    void parseRejectsUnknownLlmProviderAndMissingValue() {
        assertThatThrownBy(() -> WebCrawlApp.parse(new String[] {"https://a.com", "--llm", "nope"}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> WebCrawlApp.parse(new String[] {"https://a.com", "--llm"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing value for --llm");
    }

    @Test
    void parseRejectsMissingFolderValue() {
        assertThatThrownBy(() -> WebCrawlApp.parse(new String[] {"https://a.com", "--folder"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing value for --folder");
    }

    @Test
    void parseReadsOptionsAndMultipleUrls() {
        var args = WebCrawlApp.parse(new String[] {"https://a.com", "--out", "out", "https://b.com", "--drivers", "4"});

        assertThat(args.urls()).containsExactly("https://a.com", "https://b.com");
        assertThat(args.out()).isEqualTo(Path.of("out"));
        assertThat(args.drivers()).isEqualTo(4);
    }

    @Test
    void parseRejectsMissingUrl() {
        assertThatThrownBy(() -> WebCrawlApp.parse(new String[] {"--out", "x"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing url, --course or --spec");
    }

    @Test
    void parseRejectsUnknownOption() {
        assertThatThrownBy(() -> WebCrawlApp.parse(new String[] {"https://a.com", "--nope"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unknown option: --nope");
    }

    @Test
    void parseRejectsMissingOptionValue() {
        assertThatThrownBy(() -> WebCrawlApp.parse(new String[] {"https://a.com", "--out"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing value for --out");
    }

    @Test
    void parseRejectsNonPositiveDrivers() {
        assertThatThrownBy(() -> WebCrawlApp.parse(new String[] {"https://a.com", "--drivers", "0"}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> WebCrawlApp.parse(new String[] {"https://a.com", "--drivers", "x"}))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void parseReadsRepeatedCourseWithoutUrls() {
        var args = WebCrawlApp.parse(new String[] {"--course", "a.txt", "--course", "b.txt"});

        assertThat(args.urls()).isEmpty();
        assertThat(args.courses()).containsExactly(Path.of("a.txt"), Path.of("b.txt"));
    }

    @Test
    void parseReadsRepeatedSpecWithoutUrls() {
        var args = WebCrawlApp.parse(new String[] {"--spec", "a", "--spec", "b"});

        assertThat(args.urls()).isEmpty();
        assertThat(args.specs()).containsExactly(Path.of("a"), Path.of("b"));
    }

    @Test
    void parseRejectsMissingSpecValue() {
        assertThatThrownBy(() -> WebCrawlApp.parse(new String[] {"--spec"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing value for --spec");
    }

    @Test
    void parseRejectsMissingCourseValue() {
        assertThatThrownBy(() -> WebCrawlApp.parse(new String[] {"--course"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing value for --course");
    }
}
