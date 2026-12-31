package tungnn.tutor.java.spring.keycloak.api.application;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tungnn.tutor.java.spring.keycloak.api.domain.NewUser;
import tungnn.tutor.java.spring.keycloak.api.domain.UserDirectory;
import tungnn.tutor.java.spring.keycloak.api.domain.UserSummary;

@Service
public class UserAdminService {

    private final UserDirectory users;

    public UserAdminService(UserDirectory users) {
        this.users = users;
    }

    public List<UserSummary> list() {
        return users.list();
    }

    public String create(NewUser user) {
        return users.create(user);
    }

    public void assignRole(UUID userId, String role) {
        users.assignRole(userId, role);
    }
}
