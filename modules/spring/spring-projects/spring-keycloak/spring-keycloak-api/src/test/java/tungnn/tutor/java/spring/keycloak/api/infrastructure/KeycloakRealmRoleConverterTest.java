package tungnn.tutor.java.spring.keycloak.api.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class KeycloakRealmRoleConverterTest {

    private final KeycloakRealmRoleConverter converter = new KeycloakRealmRoleConverter();

    @Test
    void mapsRealmRoles() {
        Jwt jwt = token().claim("realm_access", Map.of("roles", List.of("user", "admin")))
                .build();

        assertThat(converter.convert(jwt))
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_user", "ROLE_admin");
    }

    @Test
    void grantsNothingWithoutRealmRoles() {
        assertThat(converter.convert(token().build())).isEmpty();
        assertThat(converter.convert(token().claim("realm_access", Map.of()).build()))
                .isEmpty();
    }

    private static Jwt.Builder token() {
        return Jwt.withTokenValue("token").header("alg", "none").subject("alice");
    }
}
