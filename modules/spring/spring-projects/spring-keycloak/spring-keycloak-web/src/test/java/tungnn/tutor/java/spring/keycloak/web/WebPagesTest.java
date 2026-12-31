package tungnn.tutor.java.spring.keycloak.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tungnn.tutor.java.spring.keycloak.web.application.ApiException;
import tungnn.tutor.java.spring.keycloak.web.application.DemoApi;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestClientRegistrations.class)
class WebPagesTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    ClientRegistrationRepository registrations;

    @MockitoBean
    DemoApi api;

    @Test
    void homeIsPublicAndOtherPagesRequireLogin() {
        assertThat(mvc.get().uri("/")).hasStatusOk().bodyText().contains("Sign in with Keycloak");
        assertThat(mvc.get().uri("/profile")).hasStatus3xxRedirection();
        assertThat(mvc.get().uri("/admin/users")).hasStatus3xxRedirection();
    }

    @Test
    void showsTheUsersMenuToAdminsOnly() {
        assertThat(mvc.get().uri("/").with(login("user"))).bodyText().doesNotContain("/admin/users");
        assertThat(mvc.get().uri("/").with(login("admin"))).bodyText().contains("/admin/users");
    }

    @Test
    void escapesDataFromTheApi() {
        when(api.users())
                .thenReturn(List.of(new DemoApi.UserSummary(
                        UUID.randomUUID().toString(), "eve", "eve@example.com", "<script>", "Demo", true)));

        assertThat(mvc.get().uri("/admin/users").with(login("admin")))
                .hasStatusOk()
                .bodyText()
                .contains("&lt;script&gt;")
                .doesNotContain("<script>");
    }

    @Test
    void showsTheReasonWhenTheApiRefuses() {
        when(api.users()).thenThrow(new ApiException("You are not allowed to do this", null));

        assertThat(mvc.get().uri("/admin/users").with(login("user")))
                .hasStatusOk()
                .bodyText()
                .contains("You are not allowed to do this");
    }

    @Test
    void keepsValidationErrorsForTheNextPage() {
        doThrow(new ApiException("email must be a well-formed email address", null))
                .when(api)
                .createUser(any());

        assertThat(mvc.post()
                        .uri("/admin/users")
                        .with(login("admin"))
                        .with(csrf())
                        .param("username", "carol"))
                .hasRedirectedUrl("/admin/users")
                .flash()
                .containsEntry("error", "email must be a well-formed email address");
    }

    @Test
    void assignsARole() {
        UUID id = UUID.randomUUID();

        assertThat(mvc.post()
                        .uri("/admin/users/{id}/roles", id)
                        .with(login("admin"))
                        .with(csrf())
                        .param("role", "user"))
                .hasRedirectedUrl("/admin/users");
        verify(api).assignRole(id, "user");
    }

    @Test
    void requiresACsrfToken() {
        assertThat(mvc.post().uri("/admin/users").with(login("admin")).param("username", "carol"))
                .hasStatus(403);
        assertThat(mvc.post().uri("/logout").with(login("user"))).hasStatus(403);
        verifyNoInteractions(api);
    }

    @Test
    void logsOutOfKeycloakToo() {
        assertThat(mvc.post().uri("/logout").with(login("user")).with(csrf()))
                .hasStatus3xxRedirection()
                .redirectedUrl()
                .startsWith(TestClientRegistrations.END_SESSION)
                .contains("id_token_hint=", "post_logout_redirect_uri=http://localhost/");
    }

    private RequestPostProcessor login(String role) {
        return oidcLogin()
                .clientRegistration(registrations.findByRegistrationId("keycloak"))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
