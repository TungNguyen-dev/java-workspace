package tungnn.tutor.java.tool.hub.app.run;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.app.config.HubProperties;
import tungnn.tutor.java.tool.hub.core.job.JobHistory;
import tungnn.tutor.java.tool.hub.core.job.JobStatus;
import tungnn.tutor.java.tool.hub.core.view.ResultView;

@Component
public class RunStore implements JobHistory {
    static final Duration RETENTION = Duration.ofDays(30);
    private static final TypeReference<LinkedHashMap<String, String>> VALUES = new TypeReference<>() {};
    private final JsonMapper json;
    private final Clock clock;
    private final Connection connection;

    @Autowired
    public RunStore(HubProperties props, JsonMapper json) {
        this(props.dataDir().resolve("runs.db"), json, Clock.systemUTC());
    }

    public RunStore(Path database, JsonMapper json, Clock clock) {
        this.json = json;
        this.clock = clock;
        try {
            Files.createDirectories(database.toAbsolutePath().getParent());
            this.connection = DriverManager.getConnection("jdbc:sqlite:" + database.toAbsolutePath());
            // auto_vacuum only takes effect when set before the first table is created
            execute("PRAGMA auto_vacuum = FULL");
            execute("""
                CREATE TABLE IF NOT EXISTS runs (
                    id TEXT PRIMARY KEY,
                    owner TEXT NOT NULL,
                    tool_id TEXT NOT NULL,
                    status TEXT NOT NULL,
                    started_at INTEGER NOT NULL,
                    finished_at INTEGER,
                    params TEXT NOT NULL,
                    error TEXT,
                    result TEXT,
                    file_name TEXT,
                    file_type TEXT,
                    file_content BLOB
                )\
                """);
            execute("CREATE INDEX IF NOT EXISTS runs_by_owner ON runs (owner, started_at)");
            // nothing can still be running when the store opens: those runs died with the previous process
            update(
                    "UPDATE runs SET status = ?, error = ?, finished_at = ? WHERE status = ?",
                    JobStatus.FAILED.name(),
                    "Interrupted by an application restart",
                    clock.millis(),
                    JobStatus.RUNNING.name());
            prune();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create the run history directory", e);
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot open the run history database " + database, e);
        }
    }

    @Override
    public synchronized void start(
            String id, String owner, String toolId, Map<String, String> values, long startedAtMs) {
        try {
            prune();
            update(
                    "INSERT INTO runs (id, owner, tool_id, status, started_at, params) VALUES (?, ?, ?, ?, ?, ?)",
                    id,
                    owner,
                    toolId,
                    JobStatus.RUNNING.name(),
                    startedAtMs,
                    json.writeValueAsString(values));
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot record run " + id, e);
        }
    }

    @Override
    public synchronized void finish(String id, JobStatus status, String error, ResultView result, ToolFile file) {
        try {
            update(
                    "UPDATE runs SET status = ?, finished_at = ?, error = ?, result = ?,"
                            + " file_name = ?, file_type = ?, file_content = ? WHERE id = ?",
                    status.name(),
                    clock.millis(),
                    error,
                    result == null ? null : json.writeValueAsString(result),
                    file == null ? null : file.filename(),
                    file == null ? null : file.contentType(),
                    file == null ? null : file.content(),
                    id);
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot record the outcome of run " + id, e);
        }
    }

    public synchronized List<RunSummary> list(String owner, String toolId, JobStatus status, int offset, int limit) {
        var sql = new StringBuilder(
                "SELECT id, tool_id, status, started_at, finished_at, error, file_name FROM runs WHERE owner = ?");
        var args = new ArrayList<Object>(List.of(owner));
        if (toolId != null) {
            sql.append(" AND tool_id = ?");
            args.add(toolId);
        }
        if (status != null) {
            sql.append(" AND status = ?");
            args.add(status.name());
        }
        sql.append(" ORDER BY started_at DESC, rowid DESC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        try (PreparedStatement statement = prepare(sql.toString(), args.toArray());
                ResultSet rows = statement.executeQuery()) {
            List<RunSummary> runs = new ArrayList<>();
            while (rows.next()) {
                long finished = rows.getLong("finished_at");
                Long finishedAt = rows.wasNull() ? null : finished;
                runs.add(new RunSummary(
                        rows.getString("id"),
                        rows.getString("tool_id"),
                        JobStatus.valueOf(rows.getString("status")),
                        rows.getLong("started_at"),
                        finishedAt,
                        rows.getString("error"),
                        rows.getString("file_name")));
            }
            return runs;
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot read the run history", e);
        }
    }

    public synchronized List<String> toolIds(String owner) {
        String sql = "SELECT DISTINCT tool_id FROM runs WHERE owner = ? ORDER BY tool_id";
        try (PreparedStatement statement = prepare(sql, owner);
                ResultSet rows = statement.executeQuery()) {
            List<String> ids = new ArrayList<>();
            while (rows.next()) ids.add(rows.getString("tool_id"));
            return ids;
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot read the run history", e);
        }
    }

    public synchronized Optional<Run> find(String owner, String id) {
        String sql = "SELECT tool_id, status, params, error, result FROM runs WHERE owner = ? AND id = ?";
        try (PreparedStatement statement = prepare(sql, owner, id);
                ResultSet row = statement.executeQuery()) {
            if (!row.next()) return Optional.empty();
            String result = row.getString("result");
            return Optional.of(new Run(
                    id,
                    row.getString("tool_id"),
                    JobStatus.valueOf(row.getString("status")),
                    json.readValue(row.getString("params"), VALUES),
                    row.getString("error"),
                    result == null ? null : json.readValue(result, ResultView.class)));
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot read run " + id, e);
        }
    }

    public synchronized Optional<ToolFile> file(String owner, String id) {
        String sql = "SELECT file_name, file_type, file_content FROM runs"
                + " WHERE owner = ? AND id = ? AND file_name IS NOT NULL";
        try (PreparedStatement statement = prepare(sql, owner, id);
                ResultSet row = statement.executeQuery()) {
            if (!row.next()) return Optional.empty();
            byte[] content = row.getBytes("file_content");
            return Optional.of(new ToolFile(
                    row.getString("file_name"), row.getString("file_type"), content == null ? new byte[0] : content));
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot read the file of run " + id, e);
        }
    }

    public synchronized boolean hasFile(String owner, String id) {
        String sql = "SELECT 1 FROM runs WHERE owner = ? AND id = ? AND file_name IS NOT NULL";
        try (PreparedStatement statement = prepare(sql, owner, id);
                ResultSet row = statement.executeQuery()) {
            return row.next();
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot read run " + id, e);
        }
    }

    @PreDestroy
    public synchronized void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot close the run history database", e);
        }
    }

    private void prune() throws SQLException {
        update(
                "DELETE FROM runs WHERE status <> ? AND started_at < ?",
                JobStatus.RUNNING.name(),
                clock.millis() - RETENTION.toMillis());
    }

    private void execute(String sql) throws SQLException {
        try (var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private void update(String sql, Object... args) throws SQLException {
        try (PreparedStatement statement = prepare(sql, args)) {
            statement.executeUpdate();
        }
    }

    private PreparedStatement prepare(String sql, Object... args) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
        return statement;
    }
}
