package tungnn.tutor.java.infra.liquibase.sample;

import java.sql.Connection;
import liquibase.command.CommandScope;
import liquibase.command.core.GenerateChangelogCommandStep;
import liquibase.command.core.helpers.DbUrlConnectionArgumentsCommandStep;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import tungnn.tutor.java.foundation.jdbc.ConnectionArgsUtils;
import tungnn.tutor.java.foundation.jdbc.ConnectionConfig;
import tungnn.tutor.java.foundation.jdbc.ConnectionUtils;

public class LiquibaseGenerateChangeLog {

    private static final String OUTPUT_FILE = "storage/db/changelog/generated-changelog.xml";
    private static final String USAGE = "Usage: " + ConnectionArgsUtils.USAGE + " [--schema <name>]";

    public static void main(String[] args) {
        ConnectionConfig config;
        try {
            config = ConnectionArgsUtils.parse(args);
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.err.println(e.getMessage());
            System.err.println(USAGE);
            System.exit(2);
            return;
        }

        try {
            try (Connection connection = ConnectionUtils.open(config)) {
                Database database = createDatabase(connection);
                if (config.schema() != null) {
                    database.setDefaultSchemaName(config.schema());
                }

                generateChangeLog(database, OUTPUT_FILE);
            }
        } catch (Exception e) {
            System.err.println("Failed to generate Liquibase changelog: " + e.getMessage());
        }
    }

    private static Database createDatabase(Connection connection) throws Exception {
        return DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(connection));
    }

    private static void generateChangeLog(Database database, String outputFile) throws Exception {

        CommandScope commandScope = new CommandScope(GenerateChangelogCommandStep.COMMAND_NAME);

        // Pass the database connection to the Liquibase command.
        commandScope.addArgumentValue(DbUrlConnectionArgumentsCommandStep.DATABASE_ARG, database);

        // Specify the output changelog file.
        commandScope.addArgumentValue(GenerateChangelogCommandStep.CHANGELOG_FILE_ARG, outputFile);

        // Execute the Liquibase generate-changelog command.
        commandScope.execute();
    }
}
