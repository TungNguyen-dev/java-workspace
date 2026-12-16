package tungnn.tutor.java.tool.financesync.core.extract;

import tungnn.tutor.java.tool.financesync.core.model.RawDocument;

public interface TransactionExtractor {

    boolean supports(RawDocument document);

    ExtractionResult extract(RawDocument document);
}
