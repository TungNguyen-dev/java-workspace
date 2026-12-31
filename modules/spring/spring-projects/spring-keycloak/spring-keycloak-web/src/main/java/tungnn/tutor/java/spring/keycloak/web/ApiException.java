package tungnn.tutor.java.spring.keycloak.web;

public class ApiException extends RuntimeException {

    public ApiException(String message, Throwable cause) {
        super(message, cause);
    }
}
