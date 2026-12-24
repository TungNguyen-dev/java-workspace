package tungnn.tutor.java.tool.financesync;

import java.time.LocalDate;
import tungnn.tutor.java.tool.financesync.core.model.Direction;
import tungnn.tutor.java.tool.financesync.core.model.Money;
import tungnn.tutor.java.tool.financesync.core.model.SourceKind;
import tungnn.tutor.java.tool.financesync.core.model.Transaction;

public final class TestTransactions {

    private TestTransactions() {}

    public static Transaction debit(
            String id, SourceKind kind, String sourceId, LocalDate date, long amount, String ref) {
        return new Transaction(
                id, "acc-1", date, Money.vnd(amount), Direction.DEBIT, "desc " + id, ref, null, kind, sourceId);
    }
}
