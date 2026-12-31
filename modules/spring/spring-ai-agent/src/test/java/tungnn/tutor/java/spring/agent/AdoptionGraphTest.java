package tungnn.tutor.java.spring.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static tungnn.tutor.java.spring.agent.ScriptUtils.book;
import static tungnn.tutor.java.spring.agent.ScriptUtils.match;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.InteractionRequiredException;
import org.springframework.ai.agent.RunException;
import org.springframework.ai.agent.RunIdentification;
import org.springframework.ai.agent.checkpoint.FileCheckpointStore;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

class AdoptionGraphTest {

    @TempDir
    Path checkpoints;

    private final ScriptedChatModel model = new ScriptedChatModel();
    private final RunIdentification runId = new RunIdentification("adoption", "0b0f6c2e-6d4c-4a5e-9a57-1f0f8d1c2b3a");
    private EmbeddedDatabase database;
    private JdbcClient jdbc;
    private DogRepository dogs;

    @BeforeEach
    void createDatabase() {
        database = new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.H2)
                .generateUniqueName(true)
                .addScripts("schema.sql", "data.sql")
                .build();
        jdbc = JdbcClient.create(database);
        dogs = new DogRepository(jdbc);
    }

    @AfterEach
    void shutDown() {
        database.shutdown();
    }

    private Agent<AdoptionRequest, PickupConfirmation> newAgent() {
        return new AdoptionGraph(model, dogs, 3).agent(new FileCheckpointStore(checkpoints.toFile()));
    }

    private List<Integer> bookedDogs() {
        return jdbc.sql("SELECT dog_id FROM pickup").query(Integer.class).list();
    }

    private String start() {
        try {
            newAgent().result(new AdoptionRequest("A calm dog for Lan"), runId);
            throw new AssertionError("expected the run to wait for an answer");
        } catch (InteractionRequiredException e) {
            return String.valueOf(e.getPayload());
        }
    }

    @Test
    void shouldWaitForTheAdopterAndBookAfterOk() {
        model.replyWithToolCall("searchDogs", "{\"keyword\": \"calm\"}");
        match(model, 4);

        assertThat(start()).contains("Captain");
        assertThat(bookedDogs()).isEmpty();
        assertThat(model.lastPrompt().getInstructions())
                .anySatisfy(message -> assertThat(message).isInstanceOf(ToolResponseMessage.class));

        book(model, "Lan");
        var confirmation = newAgent().<String>resumeResult(runId, " OK ").output();

        assertThat(confirmation.dogId()).isEqualTo(4);
        assertThat(confirmation.dogName()).isEqualTo("Captain");
        assertThat(confirmation.adopterName()).isEqualTo("Lan");
        assertThat(bookedDogs()).containsExactly(4);
    }

    @Test
    void shouldAskTheModelAgainWhenTheDogDoesNotExist() {
        match(model, 42);
        match(model, 3);

        assertThat(start()).contains("Mochi");
        assertThat(model.lastPrompt().getContents()).contains("no adoptable dog with id 42");
    }

    @Test
    void shouldGiveUpAfterTheMaximumNumberOfAttempts() {
        match(model, 42);
        match(model, 43);
        match(model, 44);

        assertThatThrownBy(() -> newAgent().result(new AdoptionRequest("Any dog"), runId))
                .isInstanceOf(RunException.class)
                .hasRootCauseInstanceOf(AdoptionException.class);
        assertThat(model.getPrompts()).hasSize(3);
    }

    @Test
    void shouldMatchAgainWithTheFeedbackOfTheAdopter() {
        match(model, 4);
        start();
        match(model, 6);

        assertThatThrownBy(() -> newAgent().resumeResult(runId, "a younger one"))
                .isInstanceOfSatisfying(
                        InteractionRequiredException.class,
                        e -> assertThat(String.valueOf(e.getPayload())).contains("Nori"));
        assertThat(model.lastPrompt().getContents()).contains("a younger one");
        assertThat(bookedDogs()).isEmpty();
    }

    @Test
    void shouldNotApproveAnUnseenDogWithTheAnswerOfARetry() {
        match(model, 4);
        start();
        model.failure("model is down");
        assertThatThrownBy(() -> newAgent().resumeResult(runId, "another one")).isInstanceOf(RunException.class);
        match(model, 6);

        assertThatThrownBy(() -> newAgent().resumeResult(runId, "ok"))
                .isInstanceOfSatisfying(
                        InteractionRequiredException.class,
                        e -> assertThat(String.valueOf(e.getPayload())).contains("Nori"));
        assertThat(bookedDogs()).isEmpty();
    }

    @Test
    void shouldNotBookADogTakenWhileWaiting() {
        match(model, 4);
        start();
        dogs.insertPickup(4, java.time.LocalDate.of(2099, 1, 1), "Someone", "other");
        book(model, "Lan");

        assertThatThrownBy(() -> newAgent().resumeResult(runId, "ok"))
                .isInstanceOf(RunException.class)
                .hasRootCauseInstanceOf(AdoptionException.class);
        assertThat(jdbc.sql("SELECT adopter_name FROM pickup")
                        .query(String.class)
                        .list())
                .containsExactly("Someone");
    }

    @Test
    void shouldBookOnceWhenTheFailedBookingIsRetried() {
        match(model, 4);
        start();
        model.replyWithToolCall("bookPickup", "{\"pickupDate\": \"2099-01-05\", \"adopterName\": \"Lan\"}")
                .failure("model is down");
        assertThatThrownBy(() -> newAgent().resumeResult(runId, "ok")).isInstanceOf(RunException.class);
        book(model, "Lan Anh");

        var confirmation = newAgent().<String>resumeResult(runId, "ok").output();

        assertThat(confirmation.adopterName()).isEqualTo("Lan");
        assertThat(bookedDogs()).containsExactly(4);
    }
}
