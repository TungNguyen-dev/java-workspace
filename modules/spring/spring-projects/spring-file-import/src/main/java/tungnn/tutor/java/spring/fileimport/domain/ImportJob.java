package tungnn.tutor.java.spring.fileimport.domain;

import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.time.Instant;
import org.hibernate.annotations.UuidGenerator;

@Entity
public class ImportJob {

    private static final int MAX_FILE_NAME_LENGTH = 255;

    @Id
    @UuidGenerator
    private String id;

    private String fileName;

    @Enumerated(EnumType.STRING)
    private ImportFormat format;

    @Enumerated(EnumType.STRING)
    private ImportStatus status;

    private int totalRows;
    private int importedRows;
    private int failedRows;
    private String message;

    @Convert(converter = InstantConverter.class)
    private Instant createdAt;

    @Convert(converter = InstantConverter.class)
    private Instant finishedAt;

    protected ImportJob() {}

    public ImportJob(String fileName, ImportFormat format, Instant createdAt) {
        this.fileName =
                fileName.length() > MAX_FILE_NAME_LENGTH ? fileName.substring(0, MAX_FILE_NAME_LENGTH) : fileName;
        this.format = format;
        this.createdAt = createdAt;
    }

    public void complete(int total, int imported, int failed, Instant now) {
        this.totalRows = total;
        this.importedRows = imported;
        this.failedRows = failed;
        this.status = failed == 0 ? ImportStatus.COMPLETED : ImportStatus.COMPLETED_WITH_ERRORS;
        this.finishedAt = now;
    }

    public void fail(int total, int imported, int failed, String reason, Instant now) {
        complete(total, imported, failed, now);
        this.status = ImportStatus.FAILED;
        this.message = reason;
    }

    public String getId() {
        return id;
    }

    public String getFileName() {
        return fileName;
    }

    public ImportFormat getFormat() {
        return format;
    }

    public ImportStatus getStatus() {
        return status;
    }

    public int getTotalRows() {
        return totalRows;
    }

    public int getImportedRows() {
        return importedRows;
    }

    public int getFailedRows() {
        return failedRows;
    }

    public String getMessage() {
        return message;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }
}
