package tungnn.tutor.java.tool.doctrans.tcm.core.quality;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Heading;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Paragraph;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;

class DoseCheckUtilsTest {

    private static MarkdownDocument doc(String formula, String composition) {
        return new MarkdownDocument(List.of(new Heading(1, "T"), new Heading(3, formula), new Paragraph(composition)));
    }

    @Test
    void shouldReadChineseAndArabicDoses() {
        assertThat(DoseCheckUtils.doses("石膏30g 知母9克 柴胡半斤 甘草三钱 黄芩二十克 生姜3~9片"))
                .containsExactlyInAnyOrder("30", "9", "0.5", "3", "20", "3", "9");
    }

    @Test
    void shouldAcceptWhenTheDosesAreKept() {
        var result =
                DoseCheckUtils.compare(doc("白虎汤", "石膏30g 知母9克"), doc("Bạch hổ thang", "Thạch cao 30 g, Tri mẫu 9 g"));

        assertThat(result.mismatches()).isEmpty();
        assertThat(result.sections()).isEqualTo(2);
    }

    @Test
    void shouldAcceptVietnameseHalfAsNumber() {
        var result = DoseCheckUtils.compare(doc("a", "柴胡半斤"), doc("b", "Sài hồ nửa cân"));

        assertThat(result.mismatches()).isEmpty();
    }

    @Test
    void shouldReportAChangedDoseWithItsSection() {
        var result =
                DoseCheckUtils.compare(doc("白虎汤", "石膏30g 知母9克"), doc("Bạch hổ thang", "Thạch cao 3 g, Tri mẫu 9 g"));

        assertThat(result.mismatches()).hasSize(1);
        var mismatch = result.mismatches().getFirst();
        assertThat(mismatch.section()).isEqualTo("白虎汤");
        assertThat(mismatch.missing()).containsExactly("30");
        assertThat(mismatch.extra()).containsExactly("3");
    }

    @Test
    void shouldReportADroppedDose() {
        var result = DoseCheckUtils.compare(doc("a", "石膏30g 知母9克"), doc("b", "Thạch cao 30 g"));

        assertThat(result.mismatches().getFirst().missing()).containsExactly("9");
    }

    @Test
    void shouldCompareTheWholeDocumentWhenTheSectionCountsDiffer() {
        var source = doc("白虎汤", "石膏30g");
        var translated = new MarkdownDocument(List.of(new Paragraph("Thạch cao 30 g")));

        var result = DoseCheckUtils.compare(source, translated);

        assertThat(result.sections()).isEqualTo(1);
        assertThat(result.mismatches()).isEmpty();
    }

    @Test
    void shouldReadVietnameseNumberWords() {
        assertThat(DoseCheckUtils.doses(
                        "một lạng, hai tiền, nửa thăng, mười hai g, hai mươi g, hai mươi mốt g, ba mươi lăm g,"
                                + " một trăm g, một trăm hai mươi lăm g, ba trăm g, mười viên, Ba chỉ"))
                .containsExactlyInAnyOrder("1", "2", "0.5", "12", "20", "21", "35", "100", "125", "300", "10", "3");
    }

    @Test
    void shouldReadVietnameseRangesAndNewUnits() {
        assertThat(DoseCheckUtils.doses("ba đến chín g, hai nắm, Một thăng, 二把, 半升"))
                .containsExactlyInAnyOrder("3", "9", "2", "1", "2", "0.5");
    }

    @Test
    void shouldReadDecomposedVietnameseText() {
        var decomposed = java.text.Normalizer.normalize("Hai lạng, nửa thăng", java.text.Normalizer.Form.NFD);

        assertThat(DoseCheckUtils.doses(decomposed)).containsExactlyInAnyOrder("2", "0.5");
    }

    @Test
    void shouldNotTreatWordsThatMerelyStartWithAUnitOrNumberAsDoses() {
        assertThat(DoseCheckUtils.doses("ba gừng, hai gốc, Bạch chỉnh, năm nay, Ba đậu, bàn chân"))
                .isEmpty();
    }

    @Test
    void shouldSkipAmbiguousConsecutiveDigitWords() {
        assertThat(DoseCheckUtils.doses("hai ba lạng")).isEmpty();
    }

    @Test
    void shouldAcceptASpelledOutTranslationOfTheSourceDoses() {
        var source = doc("白虎汤", "石膏一两，知母六钱，粳米半升，竹叶二把，石膏一斤，麦冬一升，人参三两");
        var translated = doc(
                "Bạch hổ thang",
                "Thạch cao 1 lạng, Tri mẫu 6 tiền, Ngạnh mễ nửa thăng, Trúc diệp hai nắm, Thạch cao một cân,"
                        + " Mạch môn một thăng, Nhân sâm ba lạng");

        assertThat(DoseCheckUtils.compare(source, translated).mismatches()).isEmpty();
    }

    @Test
    void shouldStillReportAWrongSpelledOutDose() {
        var result = DoseCheckUtils.compare(doc("a", "人参三两"), doc("b", "Nhân sâm hai lạng"));

        assertThat(result.mismatches().getFirst().missing()).containsExactly("3");
        assertThat(result.mismatches().getFirst().extra()).containsExactly("2");
    }

    @Test
    void shouldReadAHalfAfterTheUnit() {
        assertThat(DoseCheckUtils.doses("一两半 một tiền rưỡi 一钱半至二钱 mười hạt"))
                .containsExactlyInAnyOrder("1.5", "1.5", "1.5", "2", "10");
    }

    @Test
    void shouldIgnoreHowOftenADoseIsRepeatedWhenTheWholeDocumentIsCompared() {
        var source = new MarkdownDocument(List.of(new Paragraph("各三十两(900 g)")));
        var translated = new MarkdownDocument(
                List.of(new Heading(3, "x"), new Paragraph("Sài hồ 30 lạng (900 g)\nCát cánh 30 lạng (900 g)")));

        assertThat(DoseCheckUtils.compare(source, translated).mismatches()).isEmpty();
    }
}
