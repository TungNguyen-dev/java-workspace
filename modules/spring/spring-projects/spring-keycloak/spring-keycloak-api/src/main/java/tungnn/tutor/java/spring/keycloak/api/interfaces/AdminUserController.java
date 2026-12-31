package tungnn.tutor.java.spring.keycloak.api.interfaces;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tungnn.tutor.java.spring.keycloak.api.application.UserAdminService;
import tungnn.tutor.java.spring.keycloak.api.domain.NewUser;
import tungnn.tutor.java.spring.keycloak.api.domain.UserSummary;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private static final Set<String> ASSIGNABLE_ROLES = Set.of("user", "admin");

    public record CreatedUser(String id) {}

    public record RoleAssignment(@NotBlank String role) {}

    private final UserAdminService users;

    public AdminUserController(UserAdminService users) {
        this.users = users;
    }

    @GetMapping
    public List<UserSummary> list() {
        return users.list();
    }

    @PostMapping
    public ResponseEntity<CreatedUser> create(@Valid @RequestBody NewUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(new CreatedUser(users.create(user)));
    }

    @PostMapping("/{id}/roles")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void assignRole(@PathVariable UUID id, @Valid @RequestBody RoleAssignment assignment) {
        if (!ASSIGNABLE_ROLES.contains(assignment.role())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only the user and admin roles can be assigned");
        }
        users.assignRole(id, assignment.role());
    }
}
