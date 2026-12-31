package tungnn.tutor.java.spring.fileimport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tungnn.tutor.java.spring.fileimport.domain.ImportJobRepository;
import tungnn.tutor.java.spring.fileimport.domain.ImportRowErrorRepository;
import tungnn.tutor.java.spring.fileimport.domain.ImportStatus;
import tungnn.tutor.java.spring.fileimport.domain.ProductRepository;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"file-import.max-rows=300", "spring.jpa.properties.hibernate.generate_statistics=true"})
@AutoConfigureMockMvc
class FileImportTest {

    private static final String HEADER = "sku,name,price,quantity\n";

    @TempDir
    static Path directory;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add(
                "spring.datasource.url",
                () -> "jdbc:sqlite:" + directory.resolve("test.db") + "?foreign_keys=on&journal_mode=WAL");
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    ProductRepository products;

    @Autowired
    ImportJobRepository jobs;

    @Autowired
    ImportRowErrorRepository errors;

    @Autowired
    EntityManagerFactory entityManagerFactory;

    @LocalServerPort
    int port;

    @BeforeEach
    void clean() {
        errors.deleteAll();
        jobs.deleteAll();
        products.deleteAll();
    }

    @Test
    void importsValidRowsAndReportsTheOthers() throws Exception {
        upload("mixed.CSV", HEADER + """
            A-1,Tea,4.50,3
            A-2,,1.999,-1
            A-1,Again,1,1
            bad sku,Cup,abc,1.5
            """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED_WITH_ERRORS"))
                .andExpect(jsonPath("$.totalRows").value(4))
                .andExpect(jsonPath("$.importedRows").value(1))
                .andExpect(jsonPath("$.failedRows").value(3));

        String id = jobs.findAll().getFirst().getId();
        mvc.perform(get("/api/imports/{id}/errors", id))
                .andExpect(jsonPath("$.page.totalElements").value(7))
                .andExpect(jsonPath("$.content[0].rowNumber").value(3))
                .andExpect(content().string(containsString("duplicates row 2: 'A-1'")));
        mvc.perform(get("/api/products"))
                .andExpect(jsonPath("$.content[0].price").value(4.50))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void secondImportUpdatesBySku() throws Exception {
        upload("a.csv", HEADER + "A-1,Tea,4.50,3\n").andExpect(status().isCreated());
        upload("b.json", "[{\"sku\":\"A-1\",\"name\":\"Black tea\",\"price\":5,\"quantity\":9}]")
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        assertThat(products.findAll()).singleElement().satisfies(product -> {
            assertThat(product.getName()).isEqualTo("Black tea");
            assertThat(product.getPrice()).isEqualByComparingTo(new BigDecimal("5.00"));
            assertThat(product.getQuantity()).isEqualTo(9);
        });
    }

    @Test
    void batchesStatements() throws Exception {
        String rows = IntStream.range(0, 250)
                .mapToObj(i -> "S-" + i + ",Item,1.00,1\n")
                .collect(Collectors.joining());
        Statistics statistics =
                entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

        for (int run = 0; run < 2; run++) {
            statistics.clear();
            upload("many.csv", HEADER + rows)
                    .andExpect(jsonPath("$.importedRows").value(250));
            // One select and one insert or update per batch of 100, plus the job itself
            assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(10);
        }
        assertThat(products.count()).isEqualTo(250);
    }

    @Test
    void rejectsWholeFilesAndRecordsTheFailure() throws Exception {
        rejected("empty.csv", "", 400, "File is empty");
        rejected("header.csv", HEADER, 400, "File has no data rows");
        rejected("columns.csv", "sku,name\nA,B\n", 400, "Missing columns: price, quantity");
        rejected("object.json", "{}", 400, "JSON root must be an array of objects");
        rejected("broken.xlsx", "nope", 400, "File is not a readable XLSX workbook");
        rejected("notes.txt", "x", 415, "Unsupported file type, expected .csv, .xlsx or .json");
        rejected("many.csv", HEADER + "A,B,1,1\n".repeat(301), 400, "File has more than 300 data rows");

        assertThat(jobs.findAll()).hasSize(7).allMatch(job -> job.getStatus() == ImportStatus.FAILED);
        assertThat(products.count()).isZero();
    }

    @Test
    void pagesEscapeUploadedText() throws Exception {
        mvc.perform(multipart("/imports")
                        .file(file("<script>x</script>.csv", HEADER + "<script>,<script>,1,1\nA-1,<script>,1,1\n")))
                .andExpect(status().is3xxRedirection());
        String id = jobs.findAll().getFirst().getId();

        for (String path : new String[] {"/", "/imports", "/imports/" + id, "/products"}) {
            mvc.perform(get(path))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("&lt;script&gt;")))
                    .andExpect(content().string(not(containsString("<script>"))));
        }
    }

    @Test
    void webUploadOfABadFileShowsTheReason() throws Exception {
        String location = mvc.perform(multipart("/imports").file(file("bad.txt", "x")))
                .andExpect(status().is3xxRedirection())
                .andReturn()
                .getResponse()
                .getRedirectedUrl();

        mvc.perform(get(location)).andExpect(content().string(containsString("Unsupported file type")));
    }

    @Test
    void unknownImportIsNotFound() throws Exception {
        mvc.perform(get("/api/imports/missing")).andExpect(status().isNotFound());
        mvc.perform(get("/api/imports/missing/errors")).andExpect(status().isNotFound());
    }

    @Test
    void oversizedUploadIsRejected() throws Exception {
        // MockMvc skips multipart limits, so this goes through the real server
        HttpResponse<String> api = post("/api/imports", 5 * 1024 * 1024 + 1);
        HttpResponse<String> web = post("/imports", 7 * 1024 * 1024);

        assertThat(api.statusCode()).isEqualTo(413);
        assertThat(api.body()).contains("File is too large");
        assertThat(web.statusCode()).isEqualTo(413);
        assertThat(web.body()).contains("File is too large", "<form");
    }

    private HttpResponse<String> post(String path, int size) throws Exception {
        String body = "--boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"big.csv\"\r\n\r\n"
                + "a".repeat(size)
                + "\r\n--boundary--\r\n";
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "multipart/form-data; boundary=boundary")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        }
    }

    private void rejected(String name, String body, int expected, String detail) throws Exception {
        upload(name, body)
                .andExpect(status().is(expected))
                .andExpect(jsonPath("$.detail").value(detail))
                .andExpect(jsonPath("$.jobId").isNotEmpty());
    }

    private ResultActions upload(String name, String body) throws Exception {
        return mvc.perform(multipart("/api/imports").file(file(name, body)));
    }

    private static MockMultipartFile file(String name, String body) {
        return new MockMultipartFile("file", name, null, body.getBytes(StandardCharsets.UTF_8));
    }
}
