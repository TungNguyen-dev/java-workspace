package tungnn.tutor.java.tool.aihistory.render;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;
import tungnn.tutor.java.jackson.JsonMapperUtils;
import tungnn.tutor.java.tool.aihistory.core.model.WorkBlock;

public final class JsonRenderer {

    private static final JsonMapper MAPPER = JsonMapperUtils.createPrettyMapper();

    private final ZoneId zone;

    public JsonRenderer(ZoneId zone) {
        this.zone = zone;
    }

    public String render(List<WorkBlock> blocks) {
        return MAPPER.writeValueAsString(blocks.stream().map(this::toMap).toList());
    }

    private Map<String, Object> toMap(WorkBlock block) {
        var map = new LinkedHashMap<String, Object>();
        map.put("tool", block.tool().cliName());
        map.put("project", block.project());
        map.put("projectPath", block.projectPath());
        map.put("start", time(block.start()));
        map.put("end", time(block.end()));
        map.put("branch", block.branch());
        map.put("models", block.models());
        map.put("summary", block.summary());
        map.put("promptCount", block.promptCount());
        map.put("prompts", block.prompts());
        map.put("files", block.files());
        map.put("sessionIds", block.sessionIds());
        return map;
    }

    private String time(Instant instant) {
        return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(
                instant.truncatedTo(ChronoUnit.SECONDS).atZone(zone));
    }
}
