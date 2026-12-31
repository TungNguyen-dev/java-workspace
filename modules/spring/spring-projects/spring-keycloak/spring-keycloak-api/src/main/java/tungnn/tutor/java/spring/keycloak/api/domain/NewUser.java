package tungnn.tutor.java.spring.keycloak.api.domain;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record NewUser(
        @NotBlank
        @Size(min = 3, max = 50)
        @Pattern(regexp = "[a-zA-Z0-9._-]*", message = "may only contain letters, digits, dot, dash and underscore")
        String username,

        @NotBlank @Email @Size(max = 200) String email,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Size(min = 8, max = 100) String password) {

    @Override
    public String toString() {
        return "NewUser[username=" + username + "]";
    }
}
