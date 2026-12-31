package tungnn.tutor.java.spring.fileimport;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class FileImportApplication {

    static void main(String[] args) {
        SpringApplication.run(FileImportApplication.class, args);
    }
}
