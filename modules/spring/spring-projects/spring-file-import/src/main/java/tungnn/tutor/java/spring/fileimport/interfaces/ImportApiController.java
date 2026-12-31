package tungnn.tutor.java.spring.fileimport.interfaces;

import java.net.URI;
import org.springframework.data.web.PagedModel;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tungnn.tutor.java.spring.fileimport.application.ImportService;
import tungnn.tutor.java.spring.fileimport.application.PageUtils;
import tungnn.tutor.java.spring.fileimport.domain.ImportJob;
import tungnn.tutor.java.spring.fileimport.domain.ImportRowError;

@RestController
@RequestMapping("/api/imports")
public class ImportApiController {

    private final ImportService imports;

    public ImportApiController(ImportService imports) {
        this.imports = imports;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportJob> upload(@RequestPart("file") MultipartFile file) {
        ImportJob job = imports.importFile(file);
        return ResponseEntity.created(URI.create("/api/imports/" + job.getId())).body(job);
    }

    @GetMapping
    public PagedModel<ImportJob> list(
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = PageUtils.DEFAULT_SIZE) int size) {
        return new PagedModel<>(imports.jobs(page, size));
    }

    @GetMapping("/{id}")
    public ImportJob get(@PathVariable String id) {
        return imports.job(id);
    }

    @GetMapping("/{id}/errors")
    public PagedModel<ImportRowError> errors(
            @PathVariable String id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = PageUtils.DEFAULT_SIZE) int size) {
        return new PagedModel<>(imports.errors(id, page, size));
    }
}
