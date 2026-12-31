package tungnn.tutor.java.spring.fileimport.application;

import org.springframework.http.HttpStatus;

public class ImportFileException extends RuntimeException {

    private final HttpStatus status;
    private final String jobId;

    public ImportFileException(HttpStatus status, String message) {
        this(status, message, null, null);
    }

    public ImportFileException(String message, Throwable cause) {
        this(HttpStatus.BAD_REQUEST, message, null, cause);
    }

    private ImportFileException(HttpStatus status, String message, String jobId, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.jobId = jobId;
    }

    public ImportFileException withJobId(String id) {
        return new ImportFileException(status, getMessage(), id, getCause());
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getJobId() {
        return jobId;
    }
}
