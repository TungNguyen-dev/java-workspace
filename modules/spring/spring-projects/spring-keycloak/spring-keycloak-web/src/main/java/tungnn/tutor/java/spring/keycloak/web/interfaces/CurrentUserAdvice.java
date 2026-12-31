package tungnn.tutor.java.spring.keycloak.web.interfaces;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.client.ClientAuthorizationException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class CurrentUserAdvice {

    @ModelAttribute("username")
    public String username(Authentication authentication) {
        return authentication == null ? null : authentication.getName();
    }

    @ModelAttribute("admin")
    public boolean admin(Authentication authentication) {
        return authentication != null
                && authentication.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .anyMatch("ROLE_admin"::equals);
    }

    // The refresh token no longer works, for example because the Keycloak session ended.
    @ExceptionHandler(ClientAuthorizationException.class)
    public String signInAgain() {
        return "redirect:/oauth2/authorization/keycloak";
    }
}
