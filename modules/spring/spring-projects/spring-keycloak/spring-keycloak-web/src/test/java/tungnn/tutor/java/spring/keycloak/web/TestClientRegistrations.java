package tungnn.tutor.java.spring.keycloak.web;

import java.util.Map;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;

// Replaces the registration built from issuer discovery, so the tests run without Keycloak.
@TestConfiguration
class TestClientRegistrations {

    static final String END_SESSION = "http://keycloak/logout";

    @Bean
    ClientRegistrationRepository clientRegistrationRepository() {
        return new InMemoryClientRegistrationRepository(ClientRegistration.withRegistrationId("keycloak")
                .clientId("demo-web")
                .clientSecret("demo-web-secret")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                .scope("openid")
                .authorizationUri("http://keycloak/auth")
                .tokenUri("http://keycloak/token")
                .jwkSetUri("http://keycloak/certs")
                .providerConfigurationMetadata(Map.of("end_session_endpoint", END_SESSION))
                .build());
    }
}
