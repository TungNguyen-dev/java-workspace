package tungnn.tutor.java.spring.keycloak.api.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withCreatedEntity;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.URI;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tungnn.tutor.java.spring.keycloak.api.domain.NewUser;
import tungnn.tutor.java.spring.keycloak.api.domain.UserSummary;

class KeycloakUserDirectoryTest {

    private static final String BASE = "http://keycloak/admin/realms/demo";
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private MockRestServiceServer server;
    private KeycloakUserDirectory directory;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        server = MockRestServiceServer.bindTo(builder).build();
        directory = new KeycloakUserDirectory(builder.build());
    }

    @AfterEach
    void verify() {
        server.verify();
    }

    @Test
    void listsUsers() {
        server.expect(requestTo(BASE + "/users?max=100")).andRespond(withSuccess("""
            [{"id":"1","username":"alice","enabled":true,"totp":false}]\
            """, MediaType.APPLICATION_JSON));

        assertThat(directory.list()).containsExactly(new UserSummary("1", "alice", null, null, null, true));
    }

    @Test
    void createsAUserAndReturnsItsId() {
        server.expect(requestTo(BASE + "/users"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                    {"username":"carol","enabled":true,\
                    "credentials":[{"type":"password","value":"carol-password","temporary":false}]}\
                    """))
                .andRespond(withCreatedEntity(URI.create(BASE + "/users/" + ID)));

        String id = directory.create(new NewUser("carol", "carol@example.com", "Carol", "Demo", "carol-password"));

        assertThat(id).isEqualTo(ID.toString());
    }

    @Test
    void assignsAnAvailableRole() {
        expectAvailableRoles("""
            [{"id":"r1","name":"user","composite":false}]\
            """);
        server.expect(requestTo(BASE + "/users/" + ID + "/role-mappings/realm"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                    [{"id":"r1","name":"user"}]\
                    """))
                .andRespond(withNoContent());

        directory.assignRole(ID, "user");
    }

    @Test
    void skipsARoleThatIsNotAvailable() {
        expectAvailableRoles("[]");

        directory.assignRole(ID, "user");
    }

    private void expectAvailableRoles(String body) {
        server.expect(requestTo(BASE + "/users/" + ID + "/role-mappings/realm/available"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }
}
