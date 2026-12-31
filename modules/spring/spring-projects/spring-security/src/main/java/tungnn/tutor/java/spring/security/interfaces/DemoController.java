package tungnn.tutor.java.spring.security.interfaces;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import tungnn.tutor.java.spring.security.application.TokenService;

@RestController
public class DemoController {

    private final TokenService tokenService;

    public DemoController(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @GetMapping("/public")
    public String publicPage() {
        return "Anyone can read this";
    }

    @PostMapping("/token")
    public String token(Authentication authentication) {
        return tokenService.issue(authentication);
    }

    @GetMapping("/api/me")
    public String me(Authentication authentication) {
        return authentication.getName();
    }

    @GetMapping("/api/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public String admin() {
        return "Admin area";
    }
}
