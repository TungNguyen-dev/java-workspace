package tungnn.tutor.java.spring.keycloak.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.client.HttpClientErrorException;
import tungnn.tutor.java.spring.keycloak.api.domain.UserDirectory;
import tungnn.tutor.java.spring.keycloak.api.infrastructure.KeycloakRealmRoleConverter;

@SpringBootTest
@AutoConfigureMockMvc
class ApiSecurityTest {

    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final String NEW_USER = """
        {"username":"carol","email":"carol@example.com","firstName":"Carol","lastName":"Demo",\
        "password":"carol-password"}\
        """;

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    UserDirectory users;

    @Test
    void allowsAnonymousPingOnly() {
        assertThat(mvc.get().uri("/api/public/ping")).hasStatusOk();
        assertThat(mvc.get().uri("/api/me")).hasStatus(401);
        assertThat(mvc.get().uri("/api/notes")).hasStatus(401);
        assertThat(mvc.get().uri("/api/admin/users")).hasStatus(401);
    }

    @Test
    void reportsTheCurrentUser() {
        assertThat(mvc.get().uri("/api/me").with(withRoles("user")))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.roles")
                .asArray()
                .containsExactly("user");
    }

    @Test
    void authorizesByRealmRole() {
        assertThat(mvc.get().uri("/api/notes").with(withRoles("user"))).hasStatusOk();
        assertThat(mvc.get().uri("/api/notes").with(withRoles())).hasStatus(403);
        assertThat(mvc.get().uri("/api/admin/users").with(withRoles("user"))).hasStatus(403);
        assertThat(mvc.get().uri("/api/admin/users").with(withRoles("admin"))).hasStatusOk();
    }

    @Test
    void createsUsers() {
        when(users.create(any())).thenReturn(USER_ID.toString());

        assertThat(create(NEW_USER))
                .hasStatus(201)
                .bodyJson()
                .extractingPath("$.id")
                .isEqualTo(USER_ID.toString());
    }

    @Test
    void rejectsAnInvalidUser() {
        assertThat(create("""
            {"username":"a b","email":"nope","firstName":"","lastName":"Demo","password":"short"}\
            """))
                .hasStatus(400)
                .bodyJson()
                .extractingPath("$.detail")
                .asString()
                .contains("username", "email", "firstName", "password");
        verifyNoInteractions(users);
    }

    @Test
    void reportsADuplicateUser() {
        when(users.create(any()))
                .thenThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflict", null, null, null));

        assertThat(create(NEW_USER)).hasStatus(409);
    }

    @Test
    void assignsAllowedRolesOnly() {
        assertThat(assign("admin")).hasStatus(204);
        verify(users).assignRole(USER_ID, "admin");

        assertThat(assign("offline_access")).hasStatus(400);
        assertThat(mvc.post()
                        .uri("/api/admin/users/not-a-uuid/roles")
                        .with(withRoles("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"user\"}"))
                .hasStatus(400);
    }

    private MockMvcTester.MockMvcRequestBuilder create(String body) {
        return mvc.post()
                .uri("/api/admin/users")
                .with(withRoles("admin"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private MockMvcTester.MockMvcRequestBuilder assign(String role) {
        return mvc.post()
                .uri("/api/admin/users/{id}/roles", USER_ID)
                .with(withRoles("admin"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"" + role + "\"}");
    }

    private static RequestPostProcessor withRoles(String... roles) {
        return jwt().jwt(token -> token.claim("realm_access", Map.of("roles", List.of(roles))))
                .authorities(new KeycloakRealmRoleConverter());
    }
}
