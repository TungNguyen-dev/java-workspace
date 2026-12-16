package tungnn.tutor.java.spring.vault;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.vault.core.VaultKeyValueOperationsSupport.KeyValueBackend;
import org.springframework.vault.core.VaultTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SecretController {

    static final String BACKEND = "secret";
    static final String WRITABLE_PATH = "spring-vault-demo";

    private final ConfigurableEnvironment environment;
    private final VaultTemplate vault;
    private final DemoProperties properties;

    // depends on the loader so the Vault property source is in place before the first request
    public SecretController(
            ConfigurableEnvironment environment,
            VaultTemplate vault,
            DemoProperties properties,
            VaultSecretsLoader loader) {
        this.environment = environment;
        this.vault = vault;
        this.properties = properties;
    }

    @GetMapping("/secrets")
    public Map<String, SecretView> secrets() {
        var views = new LinkedHashMap<String, SecretView>();
        for (var name : properties.secretNames()) {
            views.put(name, viewOf(name));
        }
        return views;
    }

    @GetMapping("/vault/{key}")
    public Map<String, Object> read(@PathVariable String key) {
        var response = vault.opsForKeyValue(BACKEND, KeyValueBackend.KV_2).get(WRITABLE_PATH);
        var value = response == null || response.getData() == null
                ? null
                : response.getData().get(key);
        return Map.of("key", key, "value", value == null ? "" : value);
    }

    // writes go straight to Vault; the Environment only sees them after a restart (or a refresh scope)
    @PutMapping("/vault/{key}")
    public Map<String, Object> write(@PathVariable String key, @RequestBody String value) {
        var kv = vault.opsForKeyValue(BACKEND, KeyValueBackend.KV_2);
        var current = kv.get(WRITABLE_PATH);
        var data = new LinkedHashMap<String, Object>();
        if (current != null && current.getData() != null) {
            data.putAll(current.getData());
        }
        data.put(key, value);
        kv.put(WRITABLE_PATH, data);
        return Map.of("key", key, "path", BACKEND + "/" + WRITABLE_PATH);
    }

    private SecretView viewOf(String name) {
        var value = environment.getProperty(name);
        String source = null;
        for (var propertySource : environment.getPropertySources()) {
            if (propertySource instanceof EnumerablePropertySource<?> enumerable && enumerable.containsProperty(name)) {
                source = propertySource.getName();
                break;
            }
        }
        return new SecretView(value != null, mask(value), source);
    }

    static String mask(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= 6 ? "***" : value.substring(0, 3) + "***" + value.substring(value.length() - 2);
    }

    public record SecretView(boolean present, String masked, String source) {}
}
