# java-foundation

General purpose Java utility library without third-party dependencies in main scope. Root package: `tungnn.tutor.java.foundation`.

| Package | Content |
| --- | --- |
| `cli` | `ArgsUtils` (see [cli](#cli)), `ArgsSpec`, `ParsedArgs` |
| `collection` | `CollectionUtils`, `MapUtils`, `ChunkUtils` (chunks collections, lists, sets, maps and streams; `AsStream` variants are lazy) |
| `lang` | `ObjectUtils`, `NumberUtils` |
| `string`, `regex` | `StringUtils`, `RegexUtils` |
| `stream` | `StreamUtils` |
| `time` | `DateTimeUtils` |
| `codec`, `security` | `EncodingUtils` (Base64, hex, URL), `HashUtils`, `RandomUtils` |
| `io` | `FileUtils`, `FileNameUtils`, `ZipUtils`, `DirectoryTreeUtils`, `ResourceUtils`, `IoStreamUtils` |
| `jdbc` | `JdbcUtils` (see [jdbc](#jdbc); nests `JdbcParameters` and `QueryOptions`), `ConnectionUtils` (opens a connection, masking passwords in errors; nests `ConnectionConfig` and `ConnectionArgsUtils`, which parses `--url`, `--user`, `--password`, `--schema` with `cli` and never echoes a value given without an option), `RowMapper`, `ConnectionCallback`, `JdbcException` |
| `concurrency` | `ThreadUtils`, `ConcurrentUtils` |
| `net` | `HttpUtils`, `SocketUtils` |
| `reflection` | `ReflectionUtils`, `BeanPropertyParserUtils`, `ReflectionScope`, `BeanPropertyScope` |

Each topic has one package directly under the root; there are no `utils` sub-packages. Static helper classes must end in `Utils`.

`ResourceUtils` takes a path relative to the `resources` root, such as `prompts/a.md`. `find...` methods return an `Optional`; `get...` methods throw `IllegalArgumentException` when the resource is missing.

## cli

`ArgsUtils.parse` reads command line arguments as described by an `ArgsSpec`. Names in the spec have no leading `--`.

```java
import tungnn.tutor.java.foundation.cli.ArgsSpec;
import tungnn.tutor.java.foundation.cli.ArgsUtils;

var spec = ArgsSpec.builder()
        .flag("translate")
        .value("to", "out", "tag")
        .requires("translate", "to")
        .build();
if (ArgsUtils.isHelp(args)) {
    System.out.println(USAGE);
    return;
}
var parsed = ArgsUtils.parse(args, spec);
var out = Path.of(parsed.value("out", "target"));
```

- Both `--name value` and `--name=value` work. After `--` every token is a positional, and `-` alone is a positional.
- A repeated option: `value` gives the last one, `values` all of them. `list` splits `a,b,c`, `map` reads `key=value[,key=value]`.
- `noPositionals()` and `positionalsFirst()` restrict positionals, `secret()` keeps them out of error messages, and `dynamicValues` accepts value options matched by a predicate.
- `ArgsSpec.ofCommands` gives each subcommand its own spec, and `ParsedArgs.command()` tells which one was used.
- Wrong input throws `IllegalArgumentException`; a broken spec or asking for an undeclared name throws `IllegalStateException`.

## jdbc

`JdbcUtils` runs prepared statements and never closes a connection that the caller passes in.

```java
import tungnn.tutor.java.foundation.jdbc.JdbcUtils;
import tungnn.tutor.java.foundation.jdbc.JdbcUtils.JdbcParameters;
import tungnn.tutor.java.foundation.jdbc.JdbcUtils.QueryOptions;

JdbcUtils.inTransaction(dataSource, conn -> {
    List<Long> ids = JdbcUtils.insertReturningKeys(
            conn, "insert into person (name) values (?)", JdbcParameters.of("Ann"), rs -> rs.getLong(1), "id");
    Optional<Long> count = JdbcUtils.queryValue(conn, "select count(*) from person", JdbcParameters.none(), Long.class);
    try (Stream<String> names = JdbcUtils.stream(
            conn,
            "select name from person",
            JdbcParameters.none(),
            rs -> rs.getString(1),
            QueryOptions.DEFAULT.withFetchSize(100).withQueryTimeout(Duration.ofSeconds(30)))) {
        names.forEach(System.out::println);
    }
    return ids;
});
```

- `queryOne` and `queryValue` return an empty `Optional` for no row or a null value, and fail when there is more than one row.
- Use `stream` in try-with-resources and consume it while the connection is open, inside the callback when there is one.
- `JdbcParameters.typed(JDBCType.VARCHAR, null)` binds a value with an explicit SQL type.
- `inTransaction` joins the caller's transaction when auto-commit is already off: it neither commits nor rolls back.
- If the rollback fails, `inTransaction` leaves auto-commit off, because turning it on would commit the open transaction. Discard that connection. The `DataSource` variant still closes it, and a pool may commit or roll back on close depending on its settings.

Driver notes:

- PostgreSQL: the fetch size only takes effect when auto-commit is off, for example inside `inTransaction`. Pass `keyColumns` to `insertReturningKeys`, otherwise every column is returned.
- MySQL: the fetch size only takes effect with `useCursorFetch=true` in the URL.
- Oracle: `insertReturningKeys` needs `keyColumns`, otherwise the key is the `ROWID`.
- `queryValue` relies on `ResultSet.getObject(int, Class)`, whose conversions differ between drivers. For example, `count(*)` is `BIGINT` on PostgreSQL, MySQL and H2 but `NUMBER` on Oracle. Use `queryOne` with `rs.getLong(1)` when a conversion is not supported.

Demo programs live in `java-sample-foundation` (`java-sample`), not here.

Schema metadata extraction lives in [`tool-db-schema-core`](../../../tool/tool-core/tool-db-schema-core/README.md).
