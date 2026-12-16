package tungnn.tutor.java.spring.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.validation.ConstraintViolationException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest
@AutoConfigureMockMvc
class ValidationTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    PriceService priceService;

    @Test
    void rejectsInvalidRequest() {
        assertThat(mvc.post()
                        .uri("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"isbn\":\"123\"}"))
                .hasStatus(400)
                .bodyJson()
                .extractingPath("$.errors.isbn")
                .isEqualTo("must be a valid ISBN-13");
    }

    @Test
    void requiresIdOnlyOnUpdate() {
        String body = "{\"title\":\"Dune\",\"isbn\":\"9780306406157\"}";
        assertThat(mvc.post()
                        .uri("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .hasStatusOk();
        assertThat(mvc.put()
                        .uri("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .hasStatus(400);
    }

    @Test
    void validatesServiceArguments() {
        assertThatThrownBy(() -> priceService.total(BigDecimal.ONE, 0))
                .isInstanceOf(ConstraintViolationException.class);
    }
}
