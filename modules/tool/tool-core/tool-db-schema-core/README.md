# tool-db-schema-core

Reads the metadata of a PostgreSQL or Oracle schema over JDBC: tables, columns, keys, check constraints, views, routines, triggers, sequences and custom types. Root package: `tungnn.tutor.java.tool.dbschema`.

| Package | Content |
| --- | --- |
| `dbschema` | `MetadataExtractor`, `DefaultMetadataExtractor`, `DbSchemaApp` |
| `model` | `DatabaseSchema` |
| `strategy` | One `MetadataExtractStrategy` per database |

## Run

`DbSchemaApp` connects to a database and prints one schema.

| Option | Required | Meaning |
| --- | --- | --- |
| `--url <jdbc-url>` | yes | JDBC URL, such as `jdbc:postgresql://localhost:5432/mydb` |
| `--user <user>` | yes | Database user |
| `--password <password>` | no | Asked on the terminal, without echo, when absent. A password given on the command line shows up in `ps` and in the shell history |
| `--schema <name>` | no | Schema to read; the connection's current schema when absent |
| `--help`, `-h` | no | Prints the usage |

The exit code is `0` on success, `1` when connecting or extracting fails and `2` on a usage error.

```bash
mvn -pl modules/tool/tool-core/tool-db-schema-core -am clean package -DskipTests
cp modules/tool/tool-core/tool-db-schema-core/target/tool-db-schema-core-0.0.1-SNAPSHOT-all.jar tools/bin/
tools/run-jar.sh tool-db-schema-core-0.0.1-SNAPSHOT-all --url jdbc:postgresql://localhost:5432/mydb --user myuser --schema public
```

## Live integration test

`PostgresMetadataExtractStrategyLiveIT` runs the PostgreSQL extractor against a Testcontainers `postgres:17` container. It needs Docker and is skipped unless `DB_LIVE_TEST=true`:

```bash
DB_LIVE_TEST=true mvn -pl modules/tool/tool-core/tool-db-schema-core -am test -Dtest=PostgresMetadataExtractStrategyLiveIT -Dsurefire.failIfNoSpecifiedTests=false
```
