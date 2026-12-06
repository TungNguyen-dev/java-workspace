package tungnn.tutor.java.ai.usage.model;

import java.time.LocalDate;

public record CostLine(String item, LocalDate day, Money amount) {}
