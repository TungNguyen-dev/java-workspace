package tungnn.tutor.java.spring.keycloak.api.interfaces;

import java.util.stream.Collectors;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Log LOG = LogFactory.getLog(ApiExceptionHandler.class);

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + " " + error.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return handleExceptionInternal(ex, ProblemDetail.forStatusAndDetail(status, detail), headers, status, request);
    }

    // Keycloak's own error bodies are not passed on, they can describe the server's internals.
    @ExceptionHandler(RestClientResponseException.class)
    public ProblemDetail keycloakError(RestClientResponseException ex) {
        return switch (ex.getStatusCode().value()) {
            case 400 -> problem(HttpStatus.BAD_REQUEST, "Keycloak rejected the request");
            case 404 -> problem(HttpStatus.NOT_FOUND, "User not found");
            case 409 -> problem(HttpStatus.CONFLICT, "A user with that username or email already exists");
            default -> unavailable(ex);
        };
    }

    @ExceptionHandler({RestClientException.class, OAuth2AuthorizationException.class})
    public ProblemDetail unavailable(RuntimeException ex) {
        LOG.error("Keycloak Admin API call failed", ex);
        return problem(HttpStatus.BAD_GATEWAY, "Keycloak Admin API call failed");
    }

    private static ProblemDetail problem(HttpStatus status, String detail) {
        return ProblemDetail.forStatusAndDetail(status, detail);
    }
}
