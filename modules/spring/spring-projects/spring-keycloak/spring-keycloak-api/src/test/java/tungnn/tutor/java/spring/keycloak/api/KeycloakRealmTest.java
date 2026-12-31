package tungnn.tutor.java.spring.keycloak.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;
import tungnn.tutor.java.spring.keycloak.api.domain.NewUser;
import tungnn.tutor.java.spring.keycloak.api.domain.UserDirectory;
import tungnn.tutor.java.spring.keycloak.api.domain.UserSummary;
import tungnn.tutor.java.spring.keycloak.api.infrastructure.KeycloakRealmRoleConverter;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class KeycloakRealmTest {

    @Container
    static final GenericContainer<?> KEYCLOAK = new GenericContainer<>("quay.io/keycloak/keycloak:26.8.4")
            .withCommand("start-dev", "--import-realm")
            .withEnv("KC_BOOTSTRAP_ADMIN_USERNAME", "admin")
            .withEnv("KC_BOOTSTRAP_ADMIN_PASSWORD", "admin")
            .withCopyFileToContainer(
                    MountableFile.forHostPath(Path.of("..", "realm", "demo-realm.json")),
                    "/opt/keycloak/data/import/demo-realm.json")
            .withExposedPorts(8080)
            .waitingFor(Wait.forHttp("/realms/demo/.well-known/openid-configuration")
                    .forPort(8080)
                    .withStartupTimeout(Duration.ofMinutes(3)));

    @DynamicPropertySource
    static void keycloakProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> url("/realms/demo"));
        registry.add(
                "spring.security.oauth2.client.provider.keycloak.token-uri",
                () -> url("/realms/demo/protocol/openid-connect/token"));
        registry.add("demo.keycloak.admin-uri", () -> url("/admin/realms/demo"));
    }

    @Autowired
    UserDirectory users;

    @Autowired
    JwtDecoder decoder;

    // The realm only allows the browser flow, so the test opens the password grant in its own container.
    @BeforeAll
    static void allowPasswordGrant() {
        String adminToken = token(
                "master",
                Map.of("grant_type", "password", "client_id", "admin-cli", "username", "admin", "password", "admin"));
        RestClient admin = RestClient.builder()
                .baseUrl(url("/admin/realms/demo"))
                .defaultHeaders(headers -> headers.setBearerAuth(adminToken))
                .build();
        List<Map<String, Object>> clients =
                admin.get().uri("/clients?clientId=demo-web").retrieve().body(new ParameterizedTypeReference<>() {});
        admin.put()
                .uri("/clients/{id}", clients.getFirst().get("id"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("clientId", "demo-web", "directAccessGrantsEnabled", true))
                .retrieve()
                .toBodilessEntity();
    }

    @Test
    void serviceAccountCanManageUsers() {
        String id = users.create(new NewUser("carol", "carol@example.com", "Carol", "Demo", "carol-password"));
        users.assignRole(UUID.fromString(id), "user");
        users.assignRole(UUID.fromString(id), "user");

        assertThat(users.list()).extracting(UserSummary::username).contains("alice", "bob", "carol");
        var jwt = decoder.decode(webToken("carol"));
        assertThat(new KeycloakRealmRoleConverter().convert(jwt))
                .extracting(Object::toString)
                .contains("ROLE_user")
                .doesNotContain("ROLE_admin");
    }

    @Test
    void acceptsOnlyTokensIssuedForTheApi() {
        assertThat(decoder.decode(webToken("alice")).getAudience()).contains("demo-api");

        String otherClient = token(
                "demo",
                Map.of(
                        "grant_type",
                        "password",
                        "client_id",
                        "admin-cli",
                        "username",
                        "alice",
                        "password",
                        "alice-password"));
        assertThatThrownBy(() -> decoder.decode(otherClient)).isInstanceOf(JwtValidationException.class);
    }

    private static String webToken(String username) {
        return token(
                "demo",
                Map.of(
                        "grant_type",
                        "password",
                        "client_id",
                        "demo-web",
                        "client_secret",
                        "demo-web-secret",
                        "username",
                        username,
                        "password",
                        username + "-password"));
    }

    private static String token(String realm, Map<String, String> parameters) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        parameters.forEach(form::add);
        Map<String, Object> response = RestClient.create()
                .post()
                .uri(url("/realms/" + realm + "/protocol/openid-connect/token"))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return (String) response.get("access_token");
    }

    private static String url(String path) {
        return "http://" + KEYCLOAK.getHost() + ":" + KEYCLOAK.getMappedPort(8080) + path;
    }
}
