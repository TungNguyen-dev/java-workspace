package tungnn.tutor.java.spring.agent;

public record AdoptionResponse(String runId, Status status, PickupConfirmation result, String question) {

    public enum Status {
        DONE,
        WAITING
    }
}
