package tungnn.tutor.java.spring.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;

import java.io.UnsupportedEncodingException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void protectsApiWithJwtAndRoles() throws UnsupportedEncodingException {
        assertThat(mvc.get().uri("/public")).hasStatusOk();
        assertThat(mvc.get().uri("/api/me")).hasStatus(401);

        String userToken = token("user");
        assertThat(mvc.get().uri("/api/me").header("Authorization", "Bearer " + userToken))
                .hasStatusOk()
                .bodyText()
                .isEqualTo("user");
        assertThat(mvc.get().uri("/api/admin").header("Authorization", "Bearer " + userToken))
                .hasStatus(403);
        assertThat(mvc.get().uri("/api/admin").header("Authorization", "Bearer " + token("admin")))
                .hasStatusOk();
    }

    private String token(String username) throws UnsupportedEncodingException {
        var result = mvc.post()
                .uri("/token")
                .with(httpBasic(username, username + "-password"))
                .exchange();
        assertThat(result).hasStatusOk();
        return result.getResponse().getContentAsString();
    }
}
