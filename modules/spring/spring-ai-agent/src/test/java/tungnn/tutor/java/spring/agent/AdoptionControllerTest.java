package tungnn.tutor.java.spring.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tungnn.tutor.java.spring.agent.ScriptUtils.book;
import static tungnn.tutor.java.spring.agent.ScriptUtils.match;

import com.jayway.jsonpath.JsonPath;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.agent.checkpoint.FileCheckpointStore;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@SpringBootTest(properties = "spring.ai.model.chat=none")
@AutoConfigureMockMvc
@Import(AdoptionControllerTest.FakeModel.class)
class AdoptionControllerTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class FakeModel {

        @Bean
        ScriptedChatModel chatModel() {
            return new ScriptedChatModel();
        }
    }

    @TempDir
    static Path checkpoints;

    @DynamicPropertySource
    static void checkpointDir(DynamicPropertyRegistry registry) {
        registry.add("agent.checkpoint-dir", checkpoints::toString);
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    ScriptedChatModel model;

    @Autowired
    DogRepository dogs;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void clearPickups() {
        jdbc.sql("DELETE FROM pickup").update();
    }

    @Test
    void shouldFinishAWaitingRunWithANewlyBuiltAgent() throws Exception {
        match(model, 1);
        var body = postJson(mvc, "/api/adoptions", "{\"text\": \"A friendly dog for Minh\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.question").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String runId = JsonPath.read(body, "$.runId");

        var store = new FileCheckpointStore(checkpoints.toFile());
        var service = new AdoptionService(new AdoptionGraph(model, dogs, 3).agent(store), store);
        var restarted = MockMvcBuilders.standaloneSetup(new AdoptionController(service, dogs))
                .build();
        book(model, "Minh");

        postJson(restarted, "/api/adoptions/" + runId + "/answer", "{\"answer\": \"ok\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.result.dogName").value("Biscuit"))
                .andExpect(jsonPath("$.result.pickupDate").value("2099-01-05"));

        postJson(mvc, "/api/adoptions/" + runId + "/answer", "{\"answer\": \"ok\"}")
                .andExpect(status().isNotFound());
        assertThat(jdbc.sql("SELECT COUNT(*) FROM pickup").query(Integer.class).single())
                .isEqualTo(1);
    }

    @Test
    void shouldRejectBadInput() throws Exception {
        postJson(mvc, "/api/adoptions", "{\"text\": \" \"}").andExpect(status().isBadRequest());
        postJson(mvc, "/api/adoptions", "not json").andExpect(status().isBadRequest());
        postJson(mvc, "/api/adoptions/not-a-uuid/answer", "{\"answer\": \"ok\"}")
                .andExpect(status().isBadRequest());
        postJson(mvc, "/api/adoptions/0b0f6c2e-6d4c-4a5e-9a57-1f0f8d1c2b3a/answer", "{}")
                .andExpect(status().isBadRequest());
        postJson(mvc, "/api/adoptions/0b0f6c2e-6d4c-4a5e-9a57-1f0f8d1c2b3a/answer", "{\"answer\": \"ok\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReportAModelFailureAsBadGateway() throws Exception {
        model.failure("model is down");

        postJson(mvc, "/api/adoptions", "{\"text\": \"Any dog\"}").andExpect(status().isBadGateway());
    }

    @Test
    void shouldListTheDogs() throws Exception {
        mvc.perform(get("/api/dogs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8));
    }

    private static ResultActions postJson(MockMvc target, String url, String json) throws Exception {
        return target.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
