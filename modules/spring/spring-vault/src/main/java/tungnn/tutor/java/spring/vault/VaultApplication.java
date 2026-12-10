package tungnn.tutor.java.spring.vault;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class VaultApplication {

    static void main(String[] args) {
        SpringApplication.run(VaultApplication.class, args);
    }
}
