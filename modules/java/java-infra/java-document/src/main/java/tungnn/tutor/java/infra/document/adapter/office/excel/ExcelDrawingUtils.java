package tungnn.tutor.java.infra.document.adapter.office.excel;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellAddress;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFSimpleShape;

public final class ExcelDrawingUtils {
    private ExcelDrawingUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static void insertImage(Workbook workbook, Sheet sheet, Cell cell, Path imagePath) {
        Objects.requireNonNull(cell, "Cell must not be null");
        insertImage(workbook, sheet, cell.getAddress(), imagePath);
    }

    public static void insertImage(Workbook workbook, Sheet sheet, CellAddress cellAddress, Path imagePath) {
        Objects.requireNonNull(cellAddress, "CellAddress must not be null");
        Objects.requireNonNull(imagePath, "ImagePath must not be null");
        if (!Files.exists(imagePath)) {
            throw new IllegalArgumentException("Image file not found: " + imagePath);
        }
        byte[] imageBytes;
        try (InputStream is = Files.newInputStream(imagePath)) {
            imageBytes = is.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read image file: " + imagePath, e);
        }
        insertImage(
                workbook,
                sheet,
                imageBytes,
                detectPictureType(imagePath),
                cellAddress.getRow(),
                cellAddress.getColumn());
    }

    public static void insertImage(
            Workbook workbook, Sheet sheet, byte[] imageBytes, int pictureType, int row, int col) {
        Objects.requireNonNull(workbook, "Workbook must not be null");
        Objects.requireNonNull(sheet, "Sheet must not be null");
        Objects.requireNonNull(imageBytes, "ImageBytes must not be null");
        int pictureIdx = workbook.addPicture(imageBytes, pictureType);
        Drawing<?> drawing = getOrCreateDrawingPatriarch(sheet);
        ClientAnchor anchor = workbook.getCreationHelper().createClientAnchor();
        anchor.setCol1(col);
        anchor.setRow1(row);
        Picture picture = drawing.createPicture(anchor, pictureIdx);
        picture.resize();
    }

    public static XSSFSimpleShape createRectangle(
            Workbook workbook, Sheet sheet, int fromCol, int fromRow, int toCol, int toRow) {
        var shape = createSimpleShape(workbook, sheet, fromCol, fromRow, toCol, toRow);
        shape.setShapeType(ShapeTypes.RECT);
        return shape;
    }

    public static XSSFSimpleShape createArrow(
            Workbook workbook, Sheet sheet, int fromCol, int fromRow, int toCol, int toRow) {
        var shape = createSimpleShape(workbook, sheet, fromCol, fromRow, toCol, toRow);
        shape.setShapeType(ShapeTypes.LINE);
        shape.setLineWidth(1.5);
        shape.getCTShape()
                .getSpPr()
                .getLn()
                .addNewHeadEnd()
                .setType(org.openxmlformats.schemas.drawingml.x2006.main.STLineEndType.NONE);
        shape.getCTShape()
                .getSpPr()
                .getLn()
                .addNewTailEnd()
                .setType(org.openxmlformats.schemas.drawingml.x2006.main.STLineEndType.TRIANGLE);
        return shape;
    }

    public static XSSFSimpleShape drawSimpleShape(
            Sheet sheet, int fromRow, int fromCol, int toRow, int toCol, int shapeType) {
        var shape = createSimpleShape(sheet.getWorkbook(), sheet, fromCol, fromRow, toCol, toRow);
        shape.setShapeType(shapeType);
        shape.setFillColor(230, 240, 250);
        shape.setLineStyleColor(0, 0, 0);
        return shape;
    }

    private static XSSFSimpleShape createSimpleShape(
            Workbook workbook, Sheet sheet, int fromCol, int fromRow, int toCol, int toRow) {
        if (!(sheet instanceof org.apache.poi.xssf.usermodel.XSSFSheet)) {
            throw new IllegalArgumentException("Drawing shapes currently supports only the .xlsx (XSSF) format");
        }
        var drawing = (XSSFDrawing) getOrCreateDrawingPatriarch(sheet);
        var anchor = (XSSFClientAnchor) createAnchor(workbook, fromCol, fromRow, toCol, toRow);
        return drawing.createSimpleShape(anchor);
    }

    public static Comment addCellComment(Cell cell, String author, String commentText) {
        Objects.requireNonNull(cell, "Cell must not be null");
        Sheet sheet = cell.getSheet();
        Workbook workbook = sheet.getWorkbook();
        CreationHelper factory = workbook.getCreationHelper();
        Drawing<?> drawing = getOrCreateDrawingPatriarch(sheet);
        ClientAnchor anchor = factory.createClientAnchor();
        anchor.setCol1(cell.getColumnIndex());
        anchor.setCol2(cell.getColumnIndex() + 2);
        anchor.setRow1(cell.getRowIndex());
        anchor.setRow2(cell.getRowIndex() + 2);
        Comment comment = drawing.createCellComment(anchor);
        RichTextString str = factory.createRichTextString(commentText);
        comment.setString(str);
        if (author != null && !author.isBlank()) {
            comment.setAuthor(author);
        }
        cell.setCellComment(comment);
        return comment;
    }

    public static Drawing<?> getOrCreateDrawingPatriarch(Sheet sheet) {
        Objects.requireNonNull(sheet, "Sheet must not be null");
        Drawing<?> drawing = sheet.getDrawingPatriarch();
        if (drawing == null) {
            drawing = sheet.createDrawingPatriarch();
        }
        return drawing;
    }

    private static ClientAnchor createAnchor(Workbook workbook, int fromCol, int fromRow, int toCol, int toRow) {
        ClientAnchor anchor = workbook.getCreationHelper().createClientAnchor();
        anchor.setCol1(fromCol);
        anchor.setRow1(fromRow);
        anchor.setCol2(toCol);
        anchor.setRow2(toRow);
        return anchor;
    }

    private static int detectPictureType(Path imagePath) {
        String mimeType = null;
        try {
            mimeType = Files.probeContentType(imagePath);
        } catch (IOException e) {
        }
        if (mimeType != null) {
            switch (mimeType.toLowerCase()) {
                case "image/png":
                    return Workbook.PICTURE_TYPE_PNG;
                case "image/jpeg":
                    return Workbook.PICTURE_TYPE_JPEG;
                case "image/bmp":
                case "image/x-ms-bmp":
                    return Workbook.PICTURE_TYPE_DIB;
                case "image/x-emf":
                    return Workbook.PICTURE_TYPE_EMF;
                case "image/x-wmf":
                    return Workbook.PICTURE_TYPE_WMF;
            }
        }
        String filename = imagePath.getFileName().toString().toLowerCase();
        if (filename.endsWith(".png")) return Workbook.PICTURE_TYPE_PNG;
        if (filename.endsWith(".jpg") || filename.endsWith(".jpeg")) return Workbook.PICTURE_TYPE_JPEG;
        if (filename.endsWith(".bmp") || filename.endsWith(".dib")) return Workbook.PICTURE_TYPE_DIB;
        throw new IllegalArgumentException("Unsupported image type: " + imagePath);
    }
}
