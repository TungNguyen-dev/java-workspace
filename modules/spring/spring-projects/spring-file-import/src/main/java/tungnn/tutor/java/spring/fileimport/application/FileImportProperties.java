package tungnn.tutor.java.spring.fileimport.application;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("file-import")
public record FileImportProperties(
        @DefaultValue("10000") @Positive int maxRows) {}
