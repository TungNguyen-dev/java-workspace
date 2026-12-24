package tungnn.tutor.java.tool.citationcheck.model;

public record Verification(String key, VerifyStatus status, String httpStatus, boolean metadataMatch, String reason) {}
