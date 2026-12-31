package tungnn.tutor.java.spring.vault.infrastructure;

import java.util.HashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.stereotype.Component;
import org.springframework.vault.core.VaultKeyValueOperationsSupport.KeyValueBackend;
import org.springframework.vault.core.VaultTemplate;
import tungnn.tutor.java.spring.vault.application.DemoProperties;

@Component
public class VaultSecretsLoader implements InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(VaultSecretsLoader.class);

    private final VaultTemplate vault;
    private final ConfigurableEnvironment environment;
    private final DemoProperties properties;

    public VaultSecretsLoader(VaultTemplate vault, ConfigurableEnvironment environment, DemoProperties properties) {
        this.vault = vault;
        this.environment = environment;
        this.properties = properties;
    }

    static String sourceName(DemoProperties.Vault vault) {
        return "vault:" + vault.backend() + "/" + vault.path();
    }

    @Override
    public void afterPropertiesSet() {
        var config = properties.vault();
        try {
            var response =
                    vault.opsForKeyValue(config.backend(), KeyValueBackend.KV_2).get(config.path());
            var values = new HashMap<String, Object>();
            if (response != null && response.getData() != null) {
                values.putAll(response.getData());
            }
            var source = new MapPropertySource(sourceName(config), values);
            // environment variables still win, the same order LlmEnvConfig uses for the tools
            var sources = environment.getPropertySources();
            if (sources.contains(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME)) {
                sources.addAfter(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, source);
            } else {
                sources.addLast(source);
            }
            log.info("Loaded {} keys from {}", values.size(), source.getName());
        } catch (RuntimeException e) {
            // fail open like LlmEnvConfig: the app starts and the secrets are simply absent
            log.warn("Could not read {} from Vault at {}: {}", sourceName(config), config.uri(), e.getMessage());
        }
    }
}
