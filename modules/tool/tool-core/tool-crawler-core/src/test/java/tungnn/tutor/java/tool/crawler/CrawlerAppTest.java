package tungnn.tutor.java.tool.crawler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.provider.LlmEffort;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;

class CrawlerAppTest {

    @Test
    void parseUsesDefaults() {
        var args = CrawlerApp.parse(new String[] {"https://a.com"});

        assertThat(args.urls()).containsExactly("https://a.com");
        assertThat(args.out()).isEqualTo(Path.of("storage", "tool-crawler-core"));
        assertThat(args.drivers()).isEqualTo(2);
    }

    @Test
    void parseUsesVaultDefaults() {
        var args = CrawlerApp.parse(new String[] {"https://a.com"});

        assertThat(args.vault()).isFalse();
        assertThat(args.folder()).isEmpty();
        assertThat(args.template()).isEqualTo("Technical/Web Clip");
    }

    @Test
    void parseReadsVaultOptions() {
        var args = CrawlerApp.parse(
                new String[] {"https://a.com", "--vault", "--folder", "Clips/Web", "--template", "Default"});

        assertThat(args.vault()).isTrue();
        assertThat(args.folder()).isEqualTo("Clips/Web");
        assertThat(args.template()).isEqualTo("Default");
    }

    @Test
    void parseReadsLlmSettingsAndDefaultsToNull() {
        assertThat(CrawlerApp.parse(new String[] {"https://a.com"}).llm()).isNull();
        var llm = CrawlerApp.parse(new String[] {
                    "https://a.com", "--provider", "claude-chat", "--model", "claude-sonnet-5.6", "--effort", "low"
                })
                .llm();
        assertThat(llm.provider()).isEqualTo(LlmProvider.CLAUDE_CHAT);
        assertThat(llm.model()).isEqualTo(LlmModel.CLAUDE_SONNET_5_6);
        assertThat(llm.effort()).isEqualTo(LlmEffort.LOW);
    }

    @Test
    void parseRejectsUnknownLlmProviderAndMissingValue() {
        assertThatThrownBy(() -> CrawlerApp.parse(new String[] {"https://a.com", "--provider", "nope", "--model", "x"}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CrawlerApp.parse(new String[] {"https://a.com", "--provider"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing value for --provider");
        assertThatThrownBy(() -> CrawlerApp.parse(new String[] {"https://a.com", "--model", "claude-sonnet-5.6"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("provider is missing");
    }

    @Test
    void parseRejectsMissingFolderValue() {
        assertThatThrownBy(() -> CrawlerApp.parse(new String[] {"https://a.com", "--folder"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing value for --folder");
    }

    @Test
    void parseReadsOptionsAndMultipleUrls() {
        var args = CrawlerApp.parse(new String[] {"https://a.com", "--out", "out", "https://b.com", "--drivers", "4"});

        assertThat(args.urls()).containsExactly("https://a.com", "https://b.com");
        assertThat(args.out()).isEqualTo(Path.of("out"));
        assertThat(args.drivers()).isEqualTo(4);
    }

    @Test
    void parseRejectsMissingUrl() {
        assertThatThrownBy(() -> CrawlerApp.parse(new String[] {"--out", "x"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing url, --course or --spec");
    }

    @Test
    void parseRejectsUnknownOption() {
        assertThatThrownBy(() -> CrawlerApp.parse(new String[] {"https://a.com", "--nope"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unknown option: --nope");
    }

    @Test
    void parseRejectsMissingOptionValue() {
        assertThatThrownBy(() -> CrawlerApp.parse(new String[] {"https://a.com", "--out"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing value for --out");
    }

    @Test
    void parseRejectsNonPositiveDrivers() {
        assertThatThrownBy(() -> CrawlerApp.parse(new String[] {"https://a.com", "--drivers", "0"}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CrawlerApp.parse(new String[] {"https://a.com", "--drivers", "x"}))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void parseReadsRepeatedCourseWithoutUrls() {
        var args = CrawlerApp.parse(new String[] {"--course", "a.txt", "--course", "b.txt"});

        assertThat(args.urls()).isEmpty();
        assertThat(args.courses()).containsExactly(Path.of("a.txt"), Path.of("b.txt"));
    }

    @Test
    void parseReadsRepeatedSpecWithoutUrls() {
        var args = CrawlerApp.parse(new String[] {"--spec", "a", "--spec", "b"});

        assertThat(args.urls()).isEmpty();
        assertThat(args.specs()).containsExactly(Path.of("a"), Path.of("b"));
    }

    @Test
    void parseRejectsMissingSpecValue() {
        assertThatThrownBy(() -> CrawlerApp.parse(new String[] {"--spec"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing value for --spec");
    }

    @Test
    void parseRejectsMissingCourseValue() {
        assertThatThrownBy(() -> CrawlerApp.parse(new String[] {"--course"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing value for --course");
    }
}
