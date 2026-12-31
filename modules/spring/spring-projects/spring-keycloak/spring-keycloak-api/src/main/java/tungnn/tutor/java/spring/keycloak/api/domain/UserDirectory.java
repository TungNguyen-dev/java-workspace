package tungnn.tutor.java.spring.keycloak.api.domain;

import java.util.List;
import java.util.UUID;

public interface UserDirectory {

    List<UserSummary> list();

    String create(NewUser user);

    void assignRole(UUID userId, String role);
}
