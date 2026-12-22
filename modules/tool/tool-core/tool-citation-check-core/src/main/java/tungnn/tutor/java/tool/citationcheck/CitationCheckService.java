package tungnn.tutor.java.tool.citationcheck;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import tungnn.tutor.java.tool.citationcheck.check.ConsistencyCheckUtils;
import tungnn.tutor.java.tool.citationcheck.document.CitationDocumentUtils;
import tungnn.tutor.java.tool.citationcheck.model.CitationOccurrence;
import tungnn.tutor.java.tool.citationcheck.model.CitationReport;
import tungnn.tutor.java.tool.citationcheck.model.ParsedReferences;
import tungnn.tutor.java.tool.citationcheck.model.Verification;
import tungnn.tutor.java.tool.citationcheck.reference.InTextCitationUtils;
import tungnn.tutor.java.tool.citationcheck.reference.ReferenceListUtils;
import tungnn.tutor.java.tool.citationcheck.verify.JdkHttpFetcher;
import tungnn.tutor.java.tool.citationcheck.verify.SourceVerifier;

public class CitationCheckService {

    private static final long DEFAULT_DELAY_MILLIS = 300;

    private final SourceVerifier verifier;
    private final long delayMillis;

    public CitationCheckService(SourceVerifier verifier, long delayMillis) {
        this.verifier = verifier;
        this.delayMillis = delayMillis;
    }

    public static CitationCheckService create() {
        return new CitationCheckService(new SourceVerifier(JdkHttpFetcher.fromEnv()), DEFAULT_DELAY_MILLIS);
    }

    public CitationReport check(String filename, byte[] content, boolean online) throws IOException {
        var paragraphs = CitationDocumentUtils.read(filename, content);
        var references = ReferenceListUtils.parse(paragraphs);
        var occurrences = InTextCitationUtils.extract(paragraphs, references);

        // Word auto-numbered lists keep no number in the text, so the list order stands for it
        var onlyNumeric = !occurrences.isEmpty()
                && occurrences.stream().flatMap(o -> o.keys().stream()).allMatch(key -> key.matches("\\d+"));
        if (onlyNumeric && !references.entries().isEmpty() && !references.numbered()) {
            references = references.withSequentialNumbers();
        }

        occurrences = keepKeysOfListStyle(occurrences, references);
        var issues = ConsistencyCheckUtils.check(references.entries(), occurrences);
        var verifications = new ArrayList<Verification>();
        if (online) {
            for (var entry : references.entries()) {
                verifications.add(verifier.verify(entry));
                pause();
            }
        }
        return new CitationReport(
                filename, references.entries(), occurrences, issues, List.copyOf(verifications), online);
    }

    // Body text such as "(Viet Nam, 2020)" looks like an author-year citation but is no citation of a numbered list
    private static List<CitationOccurrence> keepKeysOfListStyle(
            List<CitationOccurrence> occurrences, ParsedReferences references) {
        if (references.entries().isEmpty()) {
            return occurrences;
        }
        var numbered = references.numbered();
        var kept = new ArrayList<CitationOccurrence>();
        for (var occurrence : occurrences) {
            var keys = occurrence.keys().stream()
                    .filter(key -> key.matches("\\d+") == numbered)
                    .toList();
            if (!keys.isEmpty()) {
                kept.add(new CitationOccurrence(
                        keys, occurrence.paragraphIndex(), occurrence.section(), occurrence.context()));
            }
        }
        return kept;
    }

    private void pause() {
        if (delayMillis <= 0) {
            return;
        }
        try {
            Thread.sleep(delayMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
