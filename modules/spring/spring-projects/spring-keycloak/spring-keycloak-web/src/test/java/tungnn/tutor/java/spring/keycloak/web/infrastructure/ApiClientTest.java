package tungnn.tutor.java.spring.keycloak.web.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tungnn.tutor.java.spring.keycloak.web.application.ApiException;
import tungnn.tutor.java.spring.keycloak.web.application.DemoApi;

class ApiClientTest {

    private MockRestServiceServer server;
    private ApiClient api;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://api");
        server = MockRestServiceServer.bindTo(builder).build();
        api = new ApiClient(builder.build());
    }

    @Test
    void readsTheCurrentUser() {
        server.expect(requestTo("http://api/api/me")).andRespond(withSuccess("""
            {"username":"alice","roles":["user"]}\
            """, MediaType.APPLICATION_JSON));

        assertThat(api.me().roles()).containsExactly("user");
    }

    @Test
    void explainsAForbiddenCall() {
        server.expect(requestTo("http://api/api/admin/users")).andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(api::users).isInstanceOf(ApiException.class).hasMessage("You are not allowed to do this");
    }

    @Test
    void passesOnTheProblemDetail() {
        server.expect(requestTo("http://api/api/admin/users"))
                .andRespond(withStatus(HttpStatus.CONFLICT)
                        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                        .body("""
                            {"status":409,"detail":"A user with that username or email already exists"}\
                            """));

        assertThatThrownBy(() -> api.createUser(new DemoApi.NewUser("carol", "c@example.com", "C", "D", "secret123")))
                .isInstanceOf(ApiException.class)
                .hasMessage("A user with that username or email already exists");
    }
}
