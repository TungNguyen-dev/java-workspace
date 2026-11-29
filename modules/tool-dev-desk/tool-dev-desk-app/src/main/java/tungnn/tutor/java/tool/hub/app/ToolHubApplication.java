package tungnn.tutor.java.tool.hub.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ToolHubApplication {
    static void main(String[] args) {
        // Spring Boot forces java.awt.headless=true by default, which hides the screen size that plugins use to tile
        // browser windows.
        var app = new SpringApplication(ToolHubApplication.class);
        app.setHeadless(false);
        app.run(args);
    }
}
