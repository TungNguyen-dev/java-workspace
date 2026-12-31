package tungnn.tutor.java.spring.keycloak.web.application;

import java.util.List;
import java.util.UUID;

public interface DemoApi {

    record CurrentUser(String username, List<String> roles) {}

    record Note(long id, String text) {}

    record UserSummary(String id, String username, String email, String firstName, String lastName, boolean enabled) {}

    record NewUser(String username, String email, String firstName, String lastName, String password) {

        @Override
        public String toString() {
            return "NewUser[username=" + username + "]";
        }
    }

    CurrentUser me();

    List<Note> notes();

    List<UserSummary> users();

    void createUser(NewUser user);

    void assignRole(UUID userId, String role);
}
