package tungnn.tutor.java.spring.actuator;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest
@AutoConfigureMockMvc
class ActuatorTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void exposesHealthCustomEndpointAndMetrics() {
        assertThat(mvc.get().uri("/actuator/health"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.components.inventory.details.stock")
                .isEqualTo(10);

        assertThat(mvc.post().uri("/actuator/inventory").contentType(MediaType.APPLICATION_JSON))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.stock")
                .isEqualTo(9);

        assertThat(mvc.get().uri("/actuator/metrics/demo.sales"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.measurements[0].value")
                .isEqualTo(1.0);
    }
}
