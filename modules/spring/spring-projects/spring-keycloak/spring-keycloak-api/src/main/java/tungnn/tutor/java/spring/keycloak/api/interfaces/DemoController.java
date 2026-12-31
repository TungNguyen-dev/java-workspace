package tungnn.tutor.java.spring.keycloak.api.interfaces;

import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class DemoController {

    public record CurrentUser(String username, List<String> roles) {}

    public record Note(long id, String text) {}

    @GetMapping("/public/ping")
    public String ping() {
        return "pong";
    }

    @GetMapping("/me")
    public CurrentUser me(Authentication authentication) {
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .sorted()
                .toList();
        return new CurrentUser(authentication.getName(), roles);
    }

    @GetMapping("/notes")
    public List<Note> notes() {
        return List.of(
                new Note(1, "Only the user role can read this"), new Note(2, "Roles come from the access token"));
    }
}
