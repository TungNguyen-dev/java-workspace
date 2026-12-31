package tungnn.tutor.java.spring.keycloak.web;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

public class ApiClient {

    public record CurrentUser(String username, List<String> roles) {}

    public record Note(long id, String text) {}

    public record UserSummary(
            String id, String username, String email, String firstName, String lastName, boolean enabled) {}

    public record NewUser(String username, String email, String firstName, String lastName, String password) {

        @Override
        public String toString() {
            return "NewUser[username=" + username + "]";
        }
    }

    private final RestClient client;

    public ApiClient(RestClient client) {
        this.client = client;
    }

    public CurrentUser me() {
        return call(() -> client.get().uri("/api/me").retrieve().body(CurrentUser.class));
    }

    public List<Note> notes() {
        return call(
                () -> client.get().uri("/api/notes").retrieve().body(new ParameterizedTypeReference<List<Note>>() {}));
    }

    public List<UserSummary> users() {
        return call(() -> client.get()
                .uri("/api/admin/users")
                .retrieve()
                .body(new ParameterizedTypeReference<List<UserSummary>>() {}));
    }

    public void createUser(NewUser user) {
        call(() -> client.post()
                .uri("/api/admin/users")
                .contentType(MediaType.APPLICATION_JSON)
                .body(user)
                .retrieve()
                .toBodilessEntity());
    }

    public void assignRole(UUID userId, String role) {
        call(() -> client.post()
                .uri("/api/admin/users/{id}/roles", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("role", role))
                .retrieve()
                .toBodilessEntity());
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientResponseException e) {
            throw new ApiException(message(e), e);
        } catch (ResourceAccessException e) {
            throw new ApiException("The API is not reachable", e);
        }
    }

    private static String message(RestClientResponseException e) {
        if (e.getStatusCode().isSameCodeAs(HttpStatus.FORBIDDEN)) {
            return "You are not allowed to do this";
        }
        if (e.getStatusCode().isSameCodeAs(HttpStatus.UNAUTHORIZED)) {
            return "The API rejected your access token";
        }
        ProblemDetail problem = e.getResponseBodyAs(ProblemDetail.class);
        return problem != null && problem.getDetail() != null
                ? problem.getDetail()
                : "The API answered " + e.getStatusCode().value();
    }
}
