package tungnn.tutor.java.spring.tool.doctrans.app.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import tungnn.tutor.java.spring.tool.doctrans.app.config.DocTransConfig;
import tungnn.tutor.java.spring.tool.doctrans.app.exception.ApiException;
import tungnn.tutor.java.spring.tool.doctrans.app.model.JobStatus;
import tungnn.tutor.java.spring.tool.doctrans.app.model.TranslationJob;
import tungnn.tutor.java.spring.tool.doctrans.app.repository.InMemoryJobRepository;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationErrorCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationOutputNameUtils;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentFormat;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationResult;
import tungnn.tutor.java.tool.doctrans.service.TranslationService;

@Service
public class TranslationJobService {
    private static final Logger LOGGER = LoggerFactory.getLogger(TranslationJobService.class);
    private final DocTransConfig config;
    private final TranslationService translationService;
    private final InMemoryJobRepository repository;
    private final ExecutorService executor;

    public TranslationJobService(
            DocTransConfig config,
            TranslationService translationService,
            InMemoryJobRepository repository,
            @Qualifier("translationJobExecutor") ExecutorService executor) {
        this.config = config;
        this.translationService = translationService;
        this.repository = repository;
        this.executor = executor;
    }

    private static String extensionOf(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1).toLowerCase();
    }

    private static ApiException badRequest(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    public TranslationJob submit(MultipartFile file, String targetLanguage) {
        var language = parseLanguage(targetLanguage);
        if (file == null || file.isEmpty()) {
            throw badRequest("INVALID_FILE", "File must not be empty");
        }
        var originalName = file.getOriginalFilename() == null ? "document" : file.getOriginalFilename();
        var extension = extensionOf(originalName);
        if (DocumentFormat.fromExtension(extension).isEmpty()) {
            throw badRequest(
                    "UNSUPPORTED_FORMAT", "Supported formats: " + DocumentFormat.supportedExtensions() + ", got: ." + extension);
        }
        var jobId = UUID.randomUUID().toString();
        var source = config.jobDir().resolve(jobId).resolve("source." + extension);
        try {
            Files.createDirectories(source.getParent());
            file.transferTo(source);
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_ERROR", "Failed to store uploaded file");
        }
        var job = TranslationJob.pending(jobId, originalName, language.name(), source);
        repository.save(job);
        executor.execute(() -> run(jobId));
        LOGGER.info("Job [{}] submitted: file={}, lang={}", jobId, originalName, language);
        return job;
    }

    public TranslationJob get(String jobId) {
        return repository
                .find(jobId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "JOB_NOT_FOUND", "Job not found: " + jobId));
    }

    public Path resultOf(TranslationJob job) {
        if (job.status() != JobStatus.COMPLETED) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "JOB_NOT_COMPLETED", "Job is " + job.status() + ", result is not available");
        }
        if (job.resultPath() == null || Files.notExists(job.resultPath())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "RESULT_NOT_FOUND", "Translated file no longer exists");
        }
        return job.resultPath();
    }

    public String downloadFilename(TranslationJob job) {
        return TranslationOutputNameUtils.translatedFileName(
                job.originalFilename(), LanguageCode.valueOf(job.targetLanguage()), job.finishedAt());
    }

    private void run(String jobId) {
        repository.update(jobId, TranslationJob::markProcessing);
        var job = repository.find(jobId).orElseThrow();
        try {
            var result = translationService.translateDocument(
                    job.sourcePath(), LanguageCode.valueOf(job.targetLanguage()));
            switch (result) {
                case DocumentTranslationResult.Success success -> {
                    repository.update(
                            jobId, j -> j.markCompleted(success.translatedDocument().path()));
                    LOGGER.info("Job [{}] completed", jobId);
                }
                case DocumentTranslationResult.Failure failure -> {
                    var err = failure.error();
                    repository.update(jobId, j -> j.markFailed(err.code(), err.message()));
                    LOGGER.error("Job [{}] failed: {}", jobId, err.message());
                }
            }
        } catch (Exception e) {
            LOGGER.error("Job [{}] crashed", jobId, e);
            repository.update(
                    jobId, j -> j.markFailed(TranslationErrorCode.UNKNOWN_ERROR.code(), e.getMessage()));
        }
    }

    private LanguageCode parseLanguage(String value) {
        try {
            return LanguageCode.valueOf(value.trim().toUpperCase());
        } catch (Exception e) {
            throw badRequest(
                    "INVALID_LANGUAGE", "targetLanguage must be one of " + Arrays.toString(LanguageCode.values()));
        }
    }
}
