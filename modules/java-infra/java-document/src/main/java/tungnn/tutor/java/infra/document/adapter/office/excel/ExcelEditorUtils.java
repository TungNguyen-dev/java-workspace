package tungnn.tutor.java.infra.document.adapter.office.excel;

import java.util.ArrayList;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;

public final class ExcelEditorUtils {
    private ExcelEditorUtils() {}

    public static Row cloneRow(Sheet sheet, int rowIndex, int templateRowIndex) {
        var sourceRow = sheet.getRow(templateRowIndex);
        if (sourceRow == null) {
            throw new IllegalArgumentException("Template row " + templateRowIndex + " does not exist");
        }
        var targetRow = sheet.getRow(rowIndex);
        if (targetRow != null) {
            sheet.removeRow(targetRow);
        }
        targetRow = sheet.createRow(rowIndex);
        copyRowContent(sourceRow, targetRow, true);
        copyMergedRegions(sheet, sourceRow.getRowNum(), targetRow.getRowNum());
        return targetRow;
    }

    public static void copyRows(Sheet sheet, int srcRowStart, int srcRowEnd, int dstRowStart) {
        if (srcRowStart > srcRowEnd) {
            return;
        }
        int rowOffset = dstRowStart - srcRowStart;
        if (rowOffset == 0) {
            return;
        }
        // Walk away from the destination so an overlapping range never reads a row that was already overwritten
        if (rowOffset > 0) {
            for (int src = srcRowEnd; src >= srcRowStart; src--) {
                cloneRow(sheet, src + rowOffset, src);
            }
        } else {
            for (int src = srcRowStart; src <= srcRowEnd; src++) {
                cloneRow(sheet, src + rowOffset, src);
            }
        }
    }

    public static void cloneRows(Sheet srcSheet, int srcFrom, int srcTo, Sheet dstSheet, int dstFrom) {
        if (srcSheet == null || dstSheet == null) {
            throw new IllegalArgumentException("Source sheet and destination sheet must not be null");
        }
        if (srcFrom > srcTo) {
            throw new IllegalArgumentException("Source 'from' row cannot be greater than 'to' row");
        }
        int rowCount = srcTo - srcFrom + 1;
        boolean sameSheet = srcSheet == dstSheet;
        var sourceRegions = new ArrayList<CellRangeAddress>();
        for (CellRangeAddress region : srcSheet.getMergedRegions()) {
            if (region.getFirstRow() >= srcFrom && region.getLastRow() <= srcTo) {
                sourceRegions.add(region.copy());
            }
        }
        if (sameSheet && dstFrom <= dstSheet.getLastRowNum()) {
            dstSheet.shiftRows(dstFrom, dstSheet.getLastRowNum(), rowCount);
        }
        for (int i = 0; i < rowCount; i++) {
            int srcRowNum = srcFrom + i;
            // Rows at or below the insertion point have moved down by rowCount
            if (sameSheet && srcRowNum >= dstFrom) {
                srcRowNum += rowCount;
            }
            Row srcRow = srcSheet.getRow(srcRowNum);
            Row dstRow = dstSheet.getRow(dstFrom + i);
            if (dstRow != null) {
                dstSheet.removeRow(dstRow);
            }
            dstRow = dstSheet.createRow(dstFrom + i);
            if (srcRow != null) {
                copyRowContent(srcRow, dstRow, true);
            }
        }
        int rowOffset = dstFrom - srcFrom;
        for (CellRangeAddress region : sourceRegions) {
            dstSheet.addMergedRegion(new CellRangeAddress(
                    region.getFirstRow() + rowOffset,
                    region.getLastRow() + rowOffset,
                    region.getFirstColumn(),
                    region.getLastColumn()));
        }
    }

    public static Row insertRow(Sheet sheet, int templateRowIndex) {
        var sourceRow = sheet.getRow(templateRowIndex);
        if (sourceRow == null) {
            throw new IllegalArgumentException("Template row " + templateRowIndex + " does not exist");
        }
        int lastRow = sheet.getLastRowNum();
        int targetRowIndex = templateRowIndex + 1;
        if (targetRowIndex <= lastRow) {
            ExcelDocumentUtils.shiftRows(sheet, targetRowIndex, lastRow, 1);
        }
        var targetRow = sheet.getRow(targetRowIndex);
        if (targetRow != null) {
            sheet.removeRow(targetRow);
        }
        targetRow = sheet.createRow(targetRowIndex);
        copyRowContent(sourceRow, targetRow, false);
        copyMergedRegions(sheet, sourceRow.getRowNum(), targetRow.getRowNum());
        return targetRow;
    }

    public static Cell getOrCreateCell(Sheet sheet, int rowNum, int colNum) {
        Row row = sheet.getRow(rowNum);
        if (row == null) {
            row = sheet.createRow(rowNum);
        }
        Cell cell = row.getCell(colNum);
        if (cell == null) {
            cell = row.createCell(colNum);
        }
        return cell;
    }

    public static Cell getOrCreateCell(Sheet sheet, String address) {
        var ref = new CellReference(address);
        return getOrCreateCell(sheet, ref.getRow(), ref.getCol());
    }

    public static void setCellValue(Sheet sheet, String address, Object value) {
        ExcelDocumentUtils.setCellValue(getOrCreateCell(sheet, address), value);
    }

    public static Object getCellValue(Sheet sheet, String address) {
        var ref = new CellReference(address);
        Row row = sheet.getRow(ref.getRow());
        if (row == null) {
            return null;
        }
        return ExcelDocumentUtils.getCellContent(row.getCell(ref.getCol()));
    }

    public static void copyCell(Cell sourceCell, Cell targetCell, boolean copyValue) {
        targetCell.setCellStyle(sourceCell.getCellStyle());
        if (sourceCell.getHyperlink() != null) {
            ExcelDocumentUtils.addHyperlinkToCell(
                    targetCell.getSheet().getWorkbook(),
                    targetCell,
                    sourceCell.getHyperlink().getAddress(),
                    sourceCell.getHyperlink().getType());
        }
        if (sourceCell.getCellComment() != null) {
            var srcComment = sourceCell.getCellComment();
            ExcelDrawingUtils.addCellComment(
                    targetCell, srcComment.getAuthor(), srcComment.getString().getString());
        }
        if (!copyValue) {
            targetCell.setBlank();
            return;
        }
        switch (sourceCell.getCellType()) {
            case BOOLEAN -> targetCell.setCellValue(sourceCell.getBooleanCellValue());
            case ERROR -> targetCell.setCellErrorValue(sourceCell.getErrorCellValue());
            case FORMULA -> targetCell.setCellFormula(sourceCell.getCellFormula());
            case NUMERIC -> targetCell.setCellValue(sourceCell.getNumericCellValue());
            case STRING -> targetCell.setCellValue(sourceCell.getRichStringCellValue());
            case BLANK -> targetCell.setBlank();
            default -> {}
        }
    }

    public static void copyMergedRegions(Sheet sheet, int sourceRowNum, int targetRowNum) {
        int numRegions = sheet.getNumMergedRegions();
        for (int i = 0; i < numRegions; i++) {
            CellRangeAddress region = sheet.getMergedRegion(i);
            if (region.getFirstRow() == sourceRowNum) {
                int rowSpan = region.getLastRow() - region.getFirstRow();
                ExcelDocumentUtils.mergeCells(
                        sheet, targetRowNum, targetRowNum + rowSpan, region.getFirstColumn(), region.getLastColumn());
            }
        }
    }

    public static void clearRowContent(Row row) {
        if (row == null) return;
        short firstCell = row.getFirstCellNum();
        short lastCell = row.getLastCellNum();
        if (firstCell < 0) return;
        for (int i = firstCell; i < lastCell; i++) {
            Cell cell = row.getCell(i);
            if (cell != null) {
                clearCellContent(cell);
            }
        }
    }

    public static void clearCellContent(Cell cell) {
        if (cell == null) return;
        if (cell.getCellType() == CellType.FORMULA) {
            cell.setCellFormula(null);
        }
        cell.setBlank();
        if (cell.getHyperlink() != null) {
            cell.removeHyperlink();
        }
    }

    public static void emptyCell(Cell cell) {
        if (cell == null) return;
        clearCellContent(cell);
        if (cell.getCellComment() != null) {
            cell.removeCellComment();
        }
        cell.setCellStyle(null);
    }

    private static void copyRowContent(Row sourceRow, Row targetRow, boolean copyValue) {
        targetRow.setHeight(sourceRow.getHeight());
        short last = sourceRow.getLastCellNum();
        for (var i = 0; i < last; i++) {
            var sourceCell = sourceRow.getCell(i);
            if (sourceCell != null) {
                copyCell(sourceCell, targetRow.createCell(i), copyValue);
            }
        }
    }
}
