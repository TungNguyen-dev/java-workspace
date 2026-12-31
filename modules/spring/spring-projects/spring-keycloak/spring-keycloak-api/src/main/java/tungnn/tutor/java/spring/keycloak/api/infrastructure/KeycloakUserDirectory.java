package tungnn.tutor.java.spring.keycloak.api.infrastructure;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import tungnn.tutor.java.spring.keycloak.api.domain.NewUser;
import tungnn.tutor.java.spring.keycloak.api.domain.UserDirectory;
import tungnn.tutor.java.spring.keycloak.api.domain.UserSummary;

public class KeycloakUserDirectory implements UserDirectory {

    private static final int PAGE_SIZE = 100;

    private record Role(String id, String name) {}

    private final RestClient client;

    public KeycloakUserDirectory(RestClient client) {
        this.client = client;
    }

    @Override
    public List<UserSummary> list() {
        return client.get().uri("/users?max={max}", PAGE_SIZE).retrieve().body(new ParameterizedTypeReference<>() {});
    }

    @Override
    public String create(NewUser user) {
        Map<String, Object> representation = Map.of(
                "username", user.username(),
                "email", user.email(),
                "firstName", user.firstName(),
                "lastName", user.lastName(),
                "enabled", true,
                "credentials", List.of(Map.of("type", "password", "value", user.password(), "temporary", false)));
        URI location = client.post()
                .uri("/users")
                .contentType(MediaType.APPLICATION_JSON)
                .body(representation)
                .retrieve()
                .toBodilessEntity()
                .getHeaders()
                .getLocation();
        if (location == null) {
            throw new IllegalStateException("Keycloak did not return the location of the new user");
        }
        String path = location.getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }

    @Override
    public void assignRole(UUID userId, String role) {
        // "available" leaves out roles the user already has, so assigning twice is a no-op. Looking the role up here
        // instead of under /roles keeps the service account free of the view-realm permission.
        List<Role> available = client.get()
                .uri("/users/{id}/role-mappings/realm/available", userId)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        available.stream()
                .filter(candidate -> candidate.name().equals(role))
                .findFirst()
                .ifPresent(found -> client.post()
                        .uri("/users/{id}/role-mappings/realm", userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(List.of(found))
                        .retrieve()
                        .toBodilessEntity());
    }
}
