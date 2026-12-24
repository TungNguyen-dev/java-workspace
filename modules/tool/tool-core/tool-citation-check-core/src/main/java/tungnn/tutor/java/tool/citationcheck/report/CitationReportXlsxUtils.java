package tungnn.tutor.java.tool.citationcheck.report;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.apache.poi.common.usermodel.HyperlinkType;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import tungnn.tutor.java.tool.citationcheck.model.CitationReport;
import tungnn.tutor.java.tool.citationcheck.model.ReferenceEntry;
import tungnn.tutor.java.tool.citationcheck.model.Verification;
import tungnn.tutor.java.tool.citationcheck.model.VerifyStatus;

public final class CitationReportXlsxUtils {

    public static final String VERIFY_SHEET = "Verify";
    public static final String INTERNAL_SHEET = "Internal";
    public static final String SUMMARY_SHEET = "Summary";
    public static final String NOT_CHECKED = "NOT CHECKED";

    private static final List<String> VERIFY_HEADERS = List.of(
            "No",
            "Citation key",
            "Location",
            "Report excerpt",
            "Authors",
            "Title",
            "Year",
            "Source",
            "URL",
            "HTTP/Status",
            "Metadata match (Y/N)",
            "Result",
            "NG reason",
            "Checked on");
    private static final int[] VERIFY_WIDTHS = {5, 14, 28, 60, 30, 50, 8, 30, 40, 14, 12, 14, 50, 12};
    private static final int RESULT_COLUMN = 11;
    private static final int URL_COLUMN = 8;

    private CitationReportXlsxUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static byte[] write(CitationReport report) throws IOException {
        try (var workbook = new XSSFWorkbook();
                var out = new ByteArrayOutputStream()) {
            var styles = new Styles(workbook);
            writeVerify(workbook, styles, report);
            writeInternal(workbook, styles, report);
            writeSummary(workbook, styles, report);
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private static void writeVerify(Workbook workbook, Styles styles, CitationReport report) {
        var sheet = workbook.createSheet(VERIFY_SHEET);
        header(sheet, styles, VERIFY_HEADERS, VERIFY_WIDTHS);

        var entries = new TreeMap<String, ReferenceEntry>(String.CASE_INSENSITIVE_ORDER);
        report.references().forEach(entry -> entries.put(entry.key(), entry));
        var verifications = new TreeMap<String, Verification>(String.CASE_INSENSITIVE_ORDER);
        report.verifications().forEach(v -> verifications.put(v.key(), v));
        var cited = new TreeMap<String, Boolean>(String.CASE_INSENSITIVE_ORDER);

        var rowIndex = 1;
        for (var occurrence : report.occurrences()) {
            var location = "Paragraph %d, section: %s".formatted(occurrence.paragraphIndex() + 1, occurrence.section());
            for (var key : occurrence.keys()) {
                cited.put(key, true);
                verifyRow(
                        sheet,
                        styles,
                        rowIndex++,
                        key,
                        location,
                        occurrence.context(),
                        entries.get(key),
                        verifications.get(key));
            }
        }
        for (var entry : report.references()) {
            if (!cited.containsKey(entry.key())) {
                verifyRow(
                        sheet,
                        styles,
                        rowIndex++,
                        entry.key(),
                        "(not cited)",
                        "",
                        entry,
                        verifications.get(entry.key()));
            }
        }
        sheet.createFreezePane(0, 1);
        sheet.setAutoFilter(new CellRangeAddress(0, Math.max(rowIndex - 1, 0), 0, VERIFY_HEADERS.size() - 1));
    }

    private static void verifyRow(
            Sheet sheet,
            Styles styles,
            int rowIndex,
            String key,
            String location,
            String excerpt,
            ReferenceEntry entry,
            Verification verification) {
        var row = sheet.createRow(rowIndex);
        String result;
        String reason = "";
        if (entry == null) {
            result = VerifyStatus.NG.name();
            reason = "Cited in the text but missing from the reference list";
        } else if (verification != null) {
            result = verification.status().name();
            reason = verification.reason();
        } else {
            result = NOT_CHECKED;
        }
        text(row, 0, String.valueOf(rowIndex));
        text(row, 1, key);
        text(row, 2, location);
        text(row, 3, excerpt);
        if (entry != null) {
            text(row, 4, entry.authors());
            text(row, 5, entry.title());
            if (entry.year() != null) {
                row.createCell(6).setCellValue(entry.year());
            }
            text(row, 7, entry.source());
            link(sheet, styles, row, entry);
        }
        if (verification != null) {
            text(row, 9, verification.httpStatus());
            text(row, 10, verification.metadataMatch() ? "Y" : "N");
        }
        var resultCell = row.createCell(RESULT_COLUMN);
        resultCell.setCellValue(result);
        resultCell.setCellStyle(styles.forResult(result));
        text(row, 12, reason);
        text(row, 13, LocalDate.now().toString());
    }

    private static void link(Sheet sheet, Styles styles, Row row, ReferenceEntry entry) {
        var target = entry.url() != null ? entry.url() : entry.doi() != null ? "https://doi.org/" + entry.doi() : null;
        if (target == null) {
            return;
        }
        var cell = row.createCell(URL_COLUMN);
        cell.setCellValue(target);
        try {
            var hyperlink = sheet.getWorkbook().getCreationHelper().createHyperlink(HyperlinkType.URL);
            hyperlink.setAddress(target);
            cell.setHyperlink(hyperlink);
            cell.setCellStyle(styles.link);
        } catch (IllegalArgumentException ignored) {
            // The text stays readable even when the target is not a valid URI
        }
    }

    private static void writeInternal(Workbook workbook, Styles styles, CitationReport report) {
        var sheet = workbook.createSheet(INTERNAL_SHEET);
        header(sheet, styles, List.of("No", "Type", "Key", "Detail"), new int[] {5, 24, 20, 90});
        var rowIndex = 1;
        for (var issue : report.issues()) {
            var row = sheet.createRow(rowIndex);
            text(row, 0, String.valueOf(rowIndex++));
            text(row, 1, issue.type());
            text(row, 2, issue.key());
            text(row, 3, issue.detail());
        }
        sheet.createFreezePane(0, 1);
        sheet.setAutoFilter(new CellRangeAddress(0, Math.max(rowIndex - 1, 0), 0, 3));
    }

    private static void writeSummary(Workbook workbook, Styles styles, CitationReport report) {
        var sheet = workbook.createSheet(SUMMARY_SHEET);
        header(sheet, styles, List.of("Metric", "Value"), new int[] {34, 80});
        var metrics = new java.util.LinkedHashMap<String, String>();
        metrics.put("File", report.filename());
        metrics.put("Checked on", LocalDate.now().toString());
        metrics.put("Online verification", report.online() ? "yes" : "no");
        metrics.put("References", String.valueOf(report.references().size()));
        metrics.put("Citations in the text", String.valueOf(report.occurrences().size()));
        metrics.put("OK", String.valueOf(report.count(VerifyStatus.OK)));
        metrics.put("NG", String.valueOf(report.count(VerifyStatus.NG)));
        metrics.put("UNVERIFIED", String.valueOf(report.count(VerifyStatus.UNVERIFIED)));
        metrics.put("Internal issues", String.valueOf(report.issues().size()));
        var rowIndex = 1;
        for (Map.Entry<String, String> metric : metrics.entrySet()) {
            var row = sheet.createRow(rowIndex++);
            text(row, 0, metric.getKey());
            text(row, 1, metric.getValue());
        }
        rowIndex++;
        var fixHeader = sheet.createRow(rowIndex++);
        text(fixHeader, 0, "References to fix");
        fixHeader.getCell(0).setCellStyle(styles.header);
        text(fixHeader, 1, "Reason");
        fixHeader.getCell(1).setCellStyle(styles.header);
        for (var verification : report.verifications()) {
            if (verification.status() == VerifyStatus.NG) {
                var row = sheet.createRow(rowIndex++);
                text(row, 0, verification.key());
                text(row, 1, verification.reason());
            }
        }
    }

    private static void header(Sheet sheet, Styles styles, List<String> headers, int[] widths) {
        var row = sheet.createRow(0);
        for (var i = 0; i < headers.size(); i++) {
            var cell = row.createCell(i);
            cell.setCellValue(headers.get(i));
            cell.setCellStyle(styles.header);
            sheet.setColumnWidth(i, widths[i] * 256);
        }
    }

    private static void text(Row row, int column, String value) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value == null ? "" : value);
    }

    private static final class Styles {
        private final CellStyle header;
        private final CellStyle ok;
        private final CellStyle ng;
        private final CellStyle unverified;
        private final CellStyle link;

        Styles(Workbook workbook) {
            var bold = workbook.createFont();
            bold.setBold(true);
            header = workbook.createCellStyle();
            header.setFont(bold);
            ok = filled(workbook, IndexedColors.LIGHT_GREEN);
            ng = filled(workbook, IndexedColors.ROSE);
            unverified = filled(workbook, IndexedColors.GREY_25_PERCENT);
            var blue = workbook.createFont();
            blue.setColor(IndexedColors.BLUE.getIndex());
            blue.setUnderline((byte) 1);
            link = workbook.createCellStyle();
            link.setFont(blue);
        }

        CellStyle forResult(String result) {
            if (VerifyStatus.OK.name().equals(result)) {
                return ok;
            }
            if (VerifyStatus.NG.name().equals(result)) {
                return ng;
            }
            return unverified;
        }

        private static CellStyle filled(Workbook workbook, IndexedColors color) {
            var style = workbook.createCellStyle();
            style.setFillForegroundColor(color.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            return style;
        }
    }
}
