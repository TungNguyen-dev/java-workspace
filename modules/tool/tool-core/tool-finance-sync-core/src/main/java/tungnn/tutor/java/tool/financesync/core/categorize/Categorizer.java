package tungnn.tutor.java.tool.financesync.core.categorize;

import java.util.Optional;
import tungnn.tutor.java.tool.financesync.core.model.Transaction;

public interface Categorizer {

    Optional<String> categorize(Transaction transaction);
}
