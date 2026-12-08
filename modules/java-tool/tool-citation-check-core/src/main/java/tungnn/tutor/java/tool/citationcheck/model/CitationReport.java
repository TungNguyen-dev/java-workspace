package tungnn.tutor.java.tool.citationcheck.model;

import java.util.List;

public record CitationReport(
        String filename,
        List<ReferenceEntry> references,
        List<CitationOccurrence> occurrences,
        List<InternalIssue> issues,
        List<Verification> verifications,
        boolean online) {

    public long count(VerifyStatus status) {
        return verifications.stream().filter(v -> v.status() == status).count();
    }
}
