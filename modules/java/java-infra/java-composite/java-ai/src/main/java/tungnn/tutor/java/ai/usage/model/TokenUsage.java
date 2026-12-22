package tungnn.tutor.java.ai.usage.model;

import java.time.LocalDate;

public record TokenUsage(String model, LocalDate day, long input, long cacheRead, long cacheWrite, long output) {}
