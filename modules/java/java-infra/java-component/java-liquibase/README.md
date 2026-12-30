# java-liquibase

Liquibase sample: `LiquibaseGenerateChangeLog` in `tungnn.tutor.java.infra.liquibase.sample`, with its own `main`. It writes `storage/db/changelog/generated-changelog.xml` from an existing database.

## Arguments

```
--url <jdbc-url> --user <user> [--password <password>] [--schema <name>]
```

The password is asked on the terminal when `--password` is absent. A password given on the command line shows up in `ps` and in the shell history. Without `--schema` the connection's default schema is used. A usage error exits with code `2`.
