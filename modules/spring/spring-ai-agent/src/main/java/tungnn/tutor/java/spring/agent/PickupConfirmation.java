package tungnn.tutor.java.spring.agent;

import java.time.LocalDate;

public record PickupConfirmation(
        Long pickupId, Integer dogId, String dogName, LocalDate pickupDate, String adopterName) {}
