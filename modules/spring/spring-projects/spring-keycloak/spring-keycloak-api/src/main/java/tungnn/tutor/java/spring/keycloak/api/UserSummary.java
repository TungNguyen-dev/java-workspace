package tungnn.tutor.java.spring.keycloak.api;

public record UserSummary(
        String id, String username, String email, String firstName, String lastName, boolean enabled) {}
