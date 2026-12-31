package tungnn.tutor.java.spring.fileimport.interfaces;

import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tungnn.tutor.java.spring.fileimport.application.ImportFileException;

@RestControllerAdvice(assignableTypes = {ImportApiController.class, ProductApiController.class})
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler
    public ProblemDetail importFailed(ImportFileException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(e.getStatus(), e.getMessage());
        problem.setProperty("jobId", e.getJobId());
        return problem;
    }
}
