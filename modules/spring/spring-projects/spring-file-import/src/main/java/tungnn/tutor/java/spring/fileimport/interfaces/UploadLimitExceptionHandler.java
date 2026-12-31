package tungnn.tutor.java.spring.fileimport.interfaces;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;
import tungnn.tutor.java.spring.fileimport.application.ImportService;
import tungnn.tutor.java.spring.fileimport.domain.ImportJob;

// Multipart parsing fails before a handler is chosen, so only an unrestricted advice sees this exception
@ControllerAdvice
public class UploadLimitExceptionHandler {

    private static final String MESSAGE = "File is too large";

    private final ImportService imports;

    public UploadLimitExceptionHandler(ImportService imports) {
        this.imports = imports;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Object tooLarge(HttpServletRequest request) {
        if (request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
            return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE)
                    .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .body(ProblemDetail.forStatusAndDetail(HttpStatus.CONTENT_TOO_LARGE, MESSAGE));
        }
        ModelAndView view = new ModelAndView("index", HttpStatus.CONTENT_TOO_LARGE);
        Page<ImportJob> recent = imports.jobs(0, PageController.RECENT_JOBS);
        view.addObject("error", MESSAGE);
        view.addObject("jobs", recent.getContent());
        return view;
    }
}
