package tungnn.tutor.java.spring.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "OLLAMA_LIVE", matches = "true")
class AdoptionLiveIT {

    @Autowired
    AdoptionService adoptions;

    @Test
    void shouldSuggestADogAndBookIt() {
        var suggestion = adoptions.start("I am Lan and I want a calm dog for my apartment.");
        assertThat(suggestion.status()).isEqualTo(AdoptionResponse.Status.WAITING);

        var done = adoptions.answer(suggestion.runId(), "ok");

        assertThat(done.status()).isEqualTo(AdoptionResponse.Status.DONE);
        assertThat(done.result().pickupId()).isNotNull();
    }
}
