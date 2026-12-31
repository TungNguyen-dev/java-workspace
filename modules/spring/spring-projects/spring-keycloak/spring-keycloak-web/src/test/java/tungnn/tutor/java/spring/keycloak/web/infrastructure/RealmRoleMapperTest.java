package tungnn.tutor.java.spring.keycloak.web.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;

class RealmRoleMapperTest {

    @Test
    void addsRolesFromTheIdToken() {
        var token = new OidcIdToken(
                "token",
                Instant.now(),
                Instant.now().plusSeconds(60),
                Map.of("sub", "bob", "realm_access", Map.of("roles", List.of("admin"))));

        assertThat(SecurityConfig.realmRoleAuthoritiesMapper().mapAuthorities(List.of(new OidcUserAuthority(token))))
                .extracting(GrantedAuthority::getAuthority)
                .contains("OIDC_USER", "ROLE_admin");
    }
}
