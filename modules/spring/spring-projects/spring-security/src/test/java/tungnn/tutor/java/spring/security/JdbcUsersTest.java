package tungnn.tutor.java.spring.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.provisioning.JdbcUserDetailsManager;
import org.springframework.security.provisioning.UserDetailsManager;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("jdbc")
class JdbcUsersTest {

    @Autowired
    UserDetailsManager users;

    @Test
    void loadsUsersFromTheDatabase() {
        assertThat(users).isInstanceOf(JdbcUserDetailsManager.class);
        assertThat(users.loadUserByUsername("admin").getAuthorities())
                .extracting("authority")
                .contains("ROLE_ADMIN");
    }
}
