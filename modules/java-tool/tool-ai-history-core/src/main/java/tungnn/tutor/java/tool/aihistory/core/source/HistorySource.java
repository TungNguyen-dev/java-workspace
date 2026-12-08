package tungnn.tutor.java.tool.aihistory.core.source;

import java.util.List;
import tungnn.tutor.java.tool.aihistory.core.aggregate.TimeWindow;
import tungnn.tutor.java.tool.aihistory.core.model.HistoryEvent;
import tungnn.tutor.java.tool.aihistory.core.model.ToolKind;

public interface HistorySource {

    ToolKind kind();

    List<HistoryEvent> read(TimeWindow window);
}
