package tungnn.tutor.java.spring.agent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.AgentRunResult;
import org.springframework.ai.agent.InteractionRequiredException;
import org.springframework.ai.agent.RunException;
import org.springframework.ai.agent.RunIdentification;
import org.springframework.ai.agent.checkpoint.CheckpointStore;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdoptionService {

    private static final Log LOG = LogFactory.getLog(AdoptionService.class);
    private static final String SESSION = "adoption";
    private static final int MAX_TEXT_LENGTH = 2000;

    private final Agent<AdoptionRequest, PickupConfirmation> agent;
    private final CheckpointStore checkpointStore;
    private final Set<String> answering = ConcurrentHashMap.newKeySet();

    public AdoptionService(Agent<AdoptionRequest, PickupConfirmation> agent, CheckpointStore checkpointStore) {
        this.agent = agent;
        this.checkpointStore = checkpointStore;
    }

    public AdoptionResponse start(String text) {
        requireText(text, "text");
        var runId = new RunIdentification(SESSION, UUID.randomUUID().toString());
        return respond(runId, () -> agent.result(new AdoptionRequest(text), runId));
    }

    public AdoptionResponse answer(String id, String answer) {
        requireText(answer, "answer");
        var runId = new RunIdentification(SESSION, canonical(id));
        if (!answering.add(runId.runId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This run is already being answered");
        }
        try {
            if (checkpointStore.getLatestSnapshot(runId) == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No waiting run " + runId.runId());
            }
            return respond(runId, () -> agent.resumeResult(runId, answer));
        } finally {
            answering.remove(runId.runId());
        }
    }

    private AdoptionResponse respond(RunIdentification runId, Supplier<AgentRunResult<PickupConfirmation>> run) {
        try {
            var confirmation = run.get().output();
            return new AdoptionResponse(runId.runId(), AdoptionResponse.Status.DONE, confirmation, null);
        } catch (InteractionRequiredException e) {
            return new AdoptionResponse(
                    runId.runId(), AdoptionResponse.Status.WAITING, null, String.valueOf(e.getPayload()));
        } catch (RunException e) {
            throw failure(e);
        }
    }

    private static ResponseStatusException failure(RunException e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof AdoptionException) {
                return new ResponseStatusException(HttpStatus.CONFLICT, cause.getMessage(), e);
            }
        }
        LOG.error("Adoption run " + e.getRunId() + " failed", e);
        return new ResponseStatusException(
                HttpStatus.BAD_GATEWAY, "The agent run failed, check that Ollama is running with the model", e);
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank() || value.length() > MAX_TEXT_LENGTH) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "'" + field + "' must have 1 to " + MAX_TEXT_LENGTH + " characters");
        }
    }

    private static String canonical(String id) {
        try {
            var canonical = UUID.fromString(id).toString();
            if (canonical.equalsIgnoreCase(id)) {
                return canonical;
            }
        } catch (IllegalArgumentException e) {
            LOG.debug("Not a UUID: " + id, e);
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The run id must be a UUID");
    }
}
