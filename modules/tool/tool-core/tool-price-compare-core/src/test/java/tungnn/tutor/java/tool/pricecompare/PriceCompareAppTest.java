package tungnn.tutor.java.tool.pricecompare;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.ai.config.LlmOptions;

class PriceCompareAppTest {

    @Test
    void parseUsesDefaults() {
        var args = PriceCompareApp.parse(new String[] {"iPhone 16"});

        assertThat(args)
                .isEqualTo(new PriceCompareApp.Args(
                        List.of("iPhone 16"),
                        null,
                        List.of(),
                        null,
                        Path.of("storage", "tool-price-compare-core"),
                        LlmOptions.NONE,
                        null,
                        2,
                        false));
    }

    @Test
    void parseReadsOptionsAndMultipleProducts() {
        var args = PriceCompareApp.parse(new String[] {
            "iPhone 16",
            "--sources",
            " tiki, ,tgdd",
            "--top=5",
            "--out",
            "out",
            "--provider",
            "claude-cli",
            "--model",
            "claude-sonnet-5.6",
            "--effort",
            "low",
            "--temperature",
            "0.2",
            "--config",
            "config.json",
            "--drivers",
            "4",
            "--headless",
            "Galaxy S24"
        });

        assertThat(args.products()).containsExactly("iPhone 16", "Galaxy S24");
        assertThat(args.sources()).containsExactly("tiki", "tgdd");
        assertThat(args.top()).isEqualTo(5);
        assertThat(args.out()).isEqualTo(Path.of("out"));
        assertThat(args.llm()).isEqualTo(new LlmOptions("claude-cli", "claude-sonnet-5.6", "low", "0.2"));
        assertThat(args.config()).isEqualTo(Path.of("config.json"));
        assertThat(args.drivers()).isEqualTo(4);
        assertThat(args.headless()).isTrue();
    }

    @Test
    void parseAppendsProductsFromTheInputFile(@TempDir Path dir) throws IOException {
        var input = Files.writeString(dir.resolve("products.txt"), "# comment\n\n  Galaxy S24  \n");

        var args = PriceCompareApp.parse(new String[] {"iPhone 16", "--input", input.toString()});

        assertThat(args.input()).isEqualTo(input);
        assertThat(args.products()).containsExactly("iPhone 16", "Galaxy S24");
    }

    @Test
    void parseRejectsAnUnreadableInputFile(@TempDir Path dir) {
        var input = dir.resolve("missing.txt");

        assertThatThrownBy(() -> PriceCompareApp.parse(new String[] {"--input", input.toString()}))
                .isInstanceOf(UncheckedIOException.class)
                .hasMessage("Cannot read " + input);
    }

    @Test
    void parseRejectsMissingProduct() {
        assertThatThrownBy(() -> PriceCompareApp.parse(new String[] {"--headless"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("At least one product name is required");
    }

    @Test
    void parseRejectsUnknownOptionAndMissingValue() {
        assertThatThrownBy(() -> PriceCompareApp.parse(new String[] {"a", "--nope"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unknown option: --nope");
        assertThatThrownBy(() -> PriceCompareApp.parse(new String[] {"a", "--out", "--headless"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing value for --out");
    }

    @Test
    void parseRejectsNonNumericTopAndDrivers() {
        assertThatThrownBy(() -> PriceCompareApp.parse(new String[] {"a", "--top", "x"}))
                .isInstanceOf(NumberFormatException.class);
        assertThatThrownBy(() -> PriceCompareApp.parse(new String[] {"a", "--drivers", "x"}))
                .isInstanceOf(NumberFormatException.class);
    }
}
