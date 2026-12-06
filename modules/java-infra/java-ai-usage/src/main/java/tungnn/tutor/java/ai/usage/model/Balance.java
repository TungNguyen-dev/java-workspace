package tungnn.tutor.java.ai.usage.model;

public record Balance(String currency, Money total, Money granted, Money toppedUp, Boolean available) {}
