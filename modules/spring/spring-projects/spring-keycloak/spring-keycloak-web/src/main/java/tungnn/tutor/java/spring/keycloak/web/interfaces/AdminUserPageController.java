package tungnn.tutor.java.spring.keycloak.web.interfaces;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tungnn.tutor.java.spring.keycloak.web.application.ApiException;
import tungnn.tutor.java.spring.keycloak.web.application.DemoApi;

@Controller
public class AdminUserPageController {

    private final DemoApi api;

    public AdminUserPageController(DemoApi api) {
        this.api = api;
    }

    // Deliberately open to every signed in user: the API is what enforces the admin role.
    @GetMapping("/admin/users")
    public String users(Model model) {
        try {
            model.addAttribute("users", api.users());
        } catch (ApiException e) {
            model.addAttribute("users", List.of());
            model.addAttribute("error", e.getMessage());
        }
        return "users";
    }

    @PostMapping("/admin/users")
    public String create(@ModelAttribute DemoApi.NewUser user, RedirectAttributes redirect) {
        try {
            api.createUser(user);
            redirect.addFlashAttribute("message", "Created " + user.username());
        } catch (ApiException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/admin/users/{id}/roles")
    public String assignRole(@PathVariable UUID id, @RequestParam String role, RedirectAttributes redirect) {
        try {
            api.assignRole(id, role);
            redirect.addFlashAttribute("message", "Assigned the " + role + " role");
        } catch (ApiException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users";
    }
}
