package tungnn.tutor.java.spring.keycloak.web.interfaces;

import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import tungnn.tutor.java.spring.keycloak.web.application.ApiException;
import tungnn.tutor.java.spring.keycloak.web.application.DemoApi;

@Controller
public class PageController {

    private final DemoApi api;

    public PageController(DemoApi api) {
        this.api = api;
    }

    @GetMapping("/")
    public String home() {
        return "home";
    }

    @GetMapping("/profile")
    public String profile(@AuthenticationPrincipal OidcUser user, Model model) {
        model.addAttribute("email", user.getEmail());
        model.addAttribute("fullName", user.getFullName());
        try {
            model.addAttribute("apiUser", api.me());
        } catch (ApiException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "profile";
    }

    @GetMapping("/notes")
    public String notes(Model model) {
        try {
            model.addAttribute("notes", api.notes());
        } catch (ApiException e) {
            model.addAttribute("notes", List.of());
            model.addAttribute("error", e.getMessage());
        }
        return "notes";
    }
}
