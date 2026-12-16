package tungnn.tutor.java.tool.financesync.config;

import tungnn.tutor.java.tool.financesync.core.model.SourceKind;

public record FileSourceConfig(
        String id, SourceKind kind, String directory, String accountId, String accountName, String layoutId) {}
