package tungnn.tutor.java.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest
@AutoConfigureMockMvc
class BookControllerTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void createsAndReadsBookInBothVersions() {
        var created = mvc.post()
                .uri("/api/books")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Dune\",\"author\":\"Herbert\"}")
                .exchange();
        assertThat(created).hasStatus(201);
        String location = created.getResponse().getHeader("Location");

        assertThat(mvc.get().uri(location))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.title")
                .isEqualTo("Dune");
        assertThat(mvc.get().uri(location).header("X-API-Version", "2"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.label")
                .isEqualTo("Dune by Herbert");
    }

    @Test
    void returnsProblemDetailForUnknownBook() {
        assertThat(mvc.get().uri("/api/books/999"))
                .hasStatus(404)
                .bodyJson()
                .extractingPath("$.title")
                .isEqualTo("Book not found");
    }
}
