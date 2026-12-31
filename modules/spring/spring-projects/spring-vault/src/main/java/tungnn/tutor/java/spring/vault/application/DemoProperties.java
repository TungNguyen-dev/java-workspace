package tungnn.tutor.java.spring.vault.application;

import java.net.URI;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("demo")
public record DemoProperties(Vault vault, List<String> secretNames) {

    public DemoProperties {
        secretNames = secretNames == null ? List.of() : List.copyOf(secretNames);
    }

    public record Vault(URI uri, String token, String backend, String path) {}
}
