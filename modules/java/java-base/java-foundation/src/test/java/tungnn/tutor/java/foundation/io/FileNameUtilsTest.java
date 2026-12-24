package tungnn.tutor.java.foundation.io;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class FileNameUtilsTest {

    @Test
    void sanitizesVietnameseAndUnsafeCharacters() {
        assertThat(FileNameUtils.sanitize("Đường đi/Huế: bản 1?.txt")).isEqualTo("Duong_diHue_ban_1.txt");
    }

    @Test
    void fallsBackToDefaultNameForBlankInput() {
        assertThat(FileNameUtils.sanitize(null)).isEqualTo("default_filename");
        assertThat(FileNameUtils.sanitize("  ")).isEqualTo("default_filename");
        assertThat(FileNameUtils.sanitize("***")).isEqualTo("default_filename");
    }

    @Test
    void escapesWindowsReservedNames() {
        assertThat(FileNameUtils.sanitize("CON")).isEqualTo("_CON");
        assertThat(FileNameUtils.sanitize("nul.txt")).isEqualTo("_nul.txt");
        assertThat(FileNameUtils.sanitize("console")).isEqualTo("console");
    }

    @Test
    void limitsLengthToBytesKeepingTheExtension() {
        var cjk = FileNameUtils.sanitize("文".repeat(200) + ".txt");
        var supplementary = new String(Character.toChars(0x20000)).repeat(100);
        var emoji = FileNameUtils.sanitize("a" + supplementary);

        assertThat(cjk.getBytes(StandardCharsets.UTF_8)).hasSizeLessThanOrEqualTo(255);
        assertThat(cjk).endsWith(".txt");
        assertThat(emoji.getBytes(StandardCharsets.UTF_8)).hasSizeLessThanOrEqualTo(255);
        assertThat(new String(emoji.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8))
                .isEqualTo(emoji);
    }

    @Test
    void parsesAndAppendsSuffix() {
        assertThat(FileNameUtils.parseExtension("a.tar.gz")).isEqualTo("gz");
        assertThat(FileNameUtils.parseExtension(".bashrc")).isEmpty();
        assertThat(FileNameUtils.appendFilenameSuffix("report.pdf", "_vi")).isEqualTo("report_vi.pdf");
        assertThat(FileNameUtils.appendFilenameSuffix("report_vi.pdf", "_vi")).isEqualTo("report_vi.pdf");
        assertThat(FileNameUtils.formatPaddedIndex(7, 3, "Part")).isEqualTo("Part 007");
    }

    @Test
    void paddedIndexAcceptsANonPositiveWidth() {
        assertThat(FileNameUtils.formatPaddedIndex(7, 0, "p")).isEqualTo("p 7");
        assertThat(FileNameUtils.formatPaddedIndex(7, -1, "p")).isEqualTo("p 7");
    }

    @Test
    void extensionIsNotTakenFromADirectoryName() {
        assertThat(FileNameUtils.parseExtension("dir.v1/file")).isEmpty();
        assertThat(FileNameUtils.parseExtension("dir/.hidden")).isEmpty();
        assertThat(FileNameUtils.parseExtension("dir.v1/file.txt")).isEqualTo("txt");
    }
}
