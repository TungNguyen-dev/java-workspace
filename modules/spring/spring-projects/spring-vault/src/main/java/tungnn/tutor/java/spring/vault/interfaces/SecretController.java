package tungnn.tutor.java.spring.vault.interfaces;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tungnn.tutor.java.spring.vault.application.SecretService;

@RestController
public class SecretController {

    private final SecretService secretService;

    public SecretController(SecretService secretService) {
        this.secretService = secretService;
    }

    @GetMapping("/secrets")
    public Map<String, SecretService.SecretView> secrets() {
        return secretService.secrets();
    }

    @GetMapping("/vault/{key}")
    public Map<String, Object> read(@PathVariable String key) {
        return secretService.read(key);
    }

    @PutMapping("/vault/{key}")
    public Map<String, Object> write(@PathVariable String key, @RequestBody String value) {
        return secretService.write(key, value);
    }
}
