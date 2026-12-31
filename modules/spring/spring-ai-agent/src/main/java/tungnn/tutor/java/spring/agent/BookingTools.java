package tungnn.tutor.java.spring.agent;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.dao.DuplicateKeyException;

// One instance per booking: the dog is fixed here so the model cannot book another one.
public class BookingTools {

    private final DogRepository dogs;
    private final int dogId;
    private final String runId;

    public BookingTools(DogRepository dogs, int dogId, String runId) {
        this.dogs = dogs;
        this.dogId = dogId;
        this.runId = runId;
    }

    @Tool(description = "Book the pickup of the accepted dog")
    public PickupConfirmation bookPickup(
            @ToolParam(description = "Pickup date, yyyy-MM-dd, not in the past") String pickupDate,
            @ToolParam(description = "Name of the adopter") String adopterName) {
        var existing = booked();
        if (existing.isPresent()) {
            return existing.get();
        }
        var date = parse(pickupDate);
        if (adopterName == null || adopterName.isBlank() || adopterName.length() > 100) {
            throw new IllegalArgumentException("The adopter name must have 1 to 100 characters");
        }
        try {
            dogs.insertPickup(dogId, date, adopterName.strip(), runId);
        } catch (DuplicateKeyException e) {
            throw new IllegalStateException("This dog has just been booked by somebody else", e);
        }
        return booked().orElseThrow();
    }

    public Optional<PickupConfirmation> booked() {
        return dogs.findPickup(dogId, runId);
    }

    private static LocalDate parse(String pickupDate) {
        try {
            var date = LocalDate.parse(pickupDate);
            if (date.isBefore(LocalDate.now())) {
                throw new IllegalArgumentException("The pickup date is in the past: " + pickupDate);
            }
            return date;
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("The pickup date must be yyyy-MM-dd: " + pickupDate, e);
        }
    }
}
