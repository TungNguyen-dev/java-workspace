package tungnn.tutor.java.spring.vault.infrastructure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.vault.authentication.TokenAuthentication;
import org.springframework.vault.client.VaultEndpoint;
import org.springframework.vault.core.VaultTemplate;
import tungnn.tutor.java.spring.vault.application.DemoProperties;

@Configuration(proxyBeanMethods = false)
public class VaultConfig {

    @Bean
    VaultTemplate vaultTemplate(DemoProperties properties) {
        var vault = properties.vault();
        return new VaultTemplate(VaultEndpoint.from(vault.uri()), new TokenAuthentication(vault.token()));
    }
}
