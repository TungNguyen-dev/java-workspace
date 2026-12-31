package tungnn.tutor.java.spring.fileimport.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import org.hibernate.annotations.UuidGenerator;

@Entity
public class ImportRowError {

    @Id
    @UuidGenerator
    private String id;

    private String jobId;

    @Column(name = "row_num")
    private int rowNumber;

    private String field;
    private String message;

    protected ImportRowError() {}

    public ImportRowError(String jobId, int rowNumber, String field, String message) {
        this.jobId = jobId;
        this.rowNumber = rowNumber;
        this.field = field;
        this.message = message;
    }

    @JsonIgnore
    public String getId() {
        return id;
    }

    @JsonIgnore
    public String getJobId() {
        return jobId;
    }

    public int getRowNumber() {
        return rowNumber;
    }

    public String getField() {
        return field;
    }

    public String getMessage() {
        return message;
    }
}
