# tool-db-schema-core

Reads the metadata of a PostgreSQL or Oracle schema over JDBC: tables, columns, keys, check constraints, views, routines, triggers, sequences and custom types. Root package: `tungnn.tutor.java.tool.dbschema`.

| Package | Content |
| --- | --- |
| `dbschema` | `MetadataExtractor`, `DefaultMetadataExtractor`, `DbSchemaApp` |
| `model` | `DatabaseSchema` |
| `strategy` | One `MetadataExtractStrategy` per database |

## Run

`DbSchemaApp` connects with `DB_URL`, `DB_USER` and `DB_PASS` and prints the schema. The schema name is set in `DbSchemaApp` (`HR` by default); change it to match the target database.

```bash
mvn -pl modules/tool/tool-core/tool-db-schema-core -am clean package -DskipTests
cp modules/tool/tool-core/tool-db-schema-core/target/tool-db-schema-core-0.0.1-SNAPSHOT-all.jar tools/bin/
tools/run-jar.sh tool-db-schema-core-0.0.1-SNAPSHOT-all
```

## Live integration test

`PostgresMetadataExtractStrategyLiveIT` runs the PostgreSQL extractor against a Testcontainers `postgres:17` container. It needs Docker and is skipped unless `DB_LIVE_TEST=true`:

```bash
DB_LIVE_TEST=true mvn -pl modules/tool/tool-core/tool-db-schema-core -am test -Dtest=PostgresMetadataExtractStrategyLiveIT -Dsurefire.failIfNoSpecifiedTests=false
```
