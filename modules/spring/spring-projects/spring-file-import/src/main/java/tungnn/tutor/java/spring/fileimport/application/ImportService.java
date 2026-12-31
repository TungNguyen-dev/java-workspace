package tungnn.tutor.java.spring.fileimport.application;

import jakarta.persistence.EntityManager;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tungnn.tutor.java.spring.fileimport.domain.ImportFormat;
import tungnn.tutor.java.spring.fileimport.domain.ImportJob;
import tungnn.tutor.java.spring.fileimport.domain.ImportJobRepository;
import tungnn.tutor.java.spring.fileimport.domain.ImportRowError;
import tungnn.tutor.java.spring.fileimport.domain.ImportRowErrorRepository;
import tungnn.tutor.java.spring.fileimport.domain.Product;
import tungnn.tutor.java.spring.fileimport.domain.ProductRepository;

@Service
public class ImportService {

    static final int BATCH_SIZE = 100;
    static final int MAX_STORED_ERRORS = 1000;

    private final Map<ImportFormat, ImportParser> parsers;
    private final RowValidator validator;
    private final ProductRepository products;
    private final ImportJobRepository jobs;
    private final ImportRowErrorRepository errors;
    private final EntityManager entityManager;
    private final TransactionTemplate transaction;
    private final FileImportProperties properties;

    public ImportService(
            List<ImportParser> parsers,
            RowValidator validator,
            ProductRepository products,
            ImportJobRepository jobs,
            ImportRowErrorRepository errors,
            EntityManager entityManager,
            TransactionTemplate transaction,
            FileImportProperties properties) {
        this.parsers = parsers.stream().collect(Collectors.toMap(ImportParser::format, Function.identity()));
        this.validator = validator;
        this.products = products;
        this.jobs = jobs;
        this.errors = errors;
        this.entityManager = entityManager;
        this.transaction = transaction;
        this.properties = properties;
    }

    public ImportJob importFile(MultipartFile file) {
        String fileName = Objects.requireNonNullElse(file.getOriginalFilename(), "");
        ImportFormat format = ImportFormat.fromFileName(fileName).orElse(null);
        ImportJob job = new ImportJob(fileName, format, Instant.now());

        List<ImportRow> rows;
        try {
            rows = read(file, format);
        } catch (ImportFileException e) {
            job.fail(0, 0, 0, e.getMessage(), Instant.now());
            throw e.withJobId(jobs.save(job).getId());
        }
        return save(job, rows);
    }

    public Page<ImportJob> jobs(int page, int size) {
        return jobs.findAll(PageUtils.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    public ImportJob job(String id) {
        return jobs.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Import not found"));
    }

    public Page<ImportRowError> errors(String jobId, int page, int size) {
        job(jobId);
        PageRequest request = PageUtils.of(page, size, Sort.by("rowNumber", "field"));
        return errors.findByJobId(jobId, request);
    }

    private List<ImportRow> read(MultipartFile file, ImportFormat format) {
        if (format == null) {
            throw new ImportFileException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported file type, expected .csv, .xlsx or .json");
        }
        if (file.isEmpty()) {
            throw new ImportFileException(HttpStatus.BAD_REQUEST, "File is empty");
        }
        Path temp = null;
        try {
            // The client file name is never used to build a path
            temp = Files.createTempFile("file-import-", ".upload");
            file.transferTo(temp);
            List<ImportRow> rows = parsers.get(format).parse(temp, properties.maxRows());
            if (rows.isEmpty()) {
                throw new ImportFileException(HttpStatus.BAD_REQUEST, "File has no data rows");
            }
            return rows;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to store the upload", e);
        } finally {
            delete(temp);
        }
    }

    private ImportJob save(ImportJob job, List<ImportRow> rows) {
        List<ProductRow> valid = new ArrayList<>();
        List<RowError> rowErrors = new ArrayList<>();
        Map<String, Integer> firstRowBySku = new HashMap<>();
        int failed = 0;
        for (ImportRow row : rows) {
            RowValidator.Result result = validator.validate(row);
            List<RowValidator.FieldError> found = result.errors();
            if (found.isEmpty()) {
                String sku = result.product().sku();
                Integer first = firstRowBySku.putIfAbsent(sku, row.rowNumber());
                if (first == null) {
                    valid.add(result.product());
                    continue;
                }
                found = List.of(RowValidator.error("sku", "duplicates row " + first, sku));
            }
            failed++;
            for (RowValidator.FieldError error : found) {
                if (rowErrors.size() < MAX_STORED_ERRORS) {
                    rowErrors.add(new RowError(row.rowNumber(), error));
                }
            }
        }

        int imported = 0;
        try {
            for (int from = 0; from < valid.size(); from += BATCH_SIZE) {
                List<ProductRow> batch = valid.subList(from, Math.min(from + BATCH_SIZE, valid.size()));
                transaction.executeWithoutResult(_ -> upsert(batch));
                imported += batch.size();
            }
        } catch (RuntimeException e) {
            job.fail(rows.size(), imported, failed, "Import stopped after " + imported + " rows", Instant.now());
            store(job, rowErrors);
            throw e;
        }
        job.complete(rows.size(), imported, failed, Instant.now());
        return store(job, rowErrors);
    }

    private void upsert(List<ProductRow> batch) {
        Map<String, Product> existing = products
                .findAllBySkuIn(batch.stream().map(ProductRow::sku).toList())
                .stream()
                .collect(Collectors.toMap(Product::getSku, Function.identity()));
        Instant now = Instant.now();
        List<Product> changed = batch.stream()
                .map(row -> {
                    Product product = existing.getOrDefault(row.sku(), new Product(row.sku()));
                    product.update(row.name(), row.price(), row.quantity(), now);
                    return product;
                })
                .toList();
        products.saveAll(changed);
        entityManager.flush();
        entityManager.clear();
    }

    private ImportJob store(ImportJob job, List<RowError> rowErrors) {
        return transaction.execute(_ -> {
            ImportJob saved = jobs.save(job);
            errors.saveAll(rowErrors.stream()
                    .map(row -> new ImportRowError(
                            saved.getId(),
                            row.rowNumber(),
                            row.error().field(),
                            row.error().message()))
                    .toList());
            return saved;
        });
    }

    private static void delete(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to delete the temporary file", e);
        }
    }

    private record RowError(int rowNumber, RowValidator.FieldError error) {}
}
