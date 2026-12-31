# java-foundation

General purpose Java utility library without third-party dependencies in main scope. Root package: `tungnn.tutor.java.foundation`.

| Package | Content |
| --- | --- |
| `collection` | `CollectionUtils`, `MapUtils`, `ChunkUtils` (chunks collections, lists, sets, maps and streams; `AsStream` variants are lazy) |
| `lang` | `ObjectUtils`, `NumberUtils` |
| `string`, `regex` | `StringUtils`, `RegexUtils` |
| `stream` | `StreamUtils` |
| `time` | `DateTimeUtils` |
| `codec`, `security` | `EncodingUtils` (Base64, hex, URL), `HashUtils`, `RandomUtils` |
| `io` | `FileUtils`, `FileNameUtils`, `ZipUtils`, `DirectoryTreeUtils`, `ResourceUtils`, `IoStreamUtils` |
| `jdbc` | `JdbcUtils`, `JdbcParameters`, `RowMapper`, `JdbcException`, `ConnectionConfig`, `ConnectionArgsUtils` (parses `--url`, `--user`, `--password`, `--schema` into a `ConnectionConfig`), `ConnectionUtils` (opens it, masking passwords in errors) |
| `multithread` | `ThreadUtils`, `ConcurrentUtils` |
| `net` | `HttpUtils`, `SocketUtils` |
| `reflection` | `ReflectionUtils`, `BeanPropertyParserUtils`, `ReflectionScope`, `BeanPropertyScope` |

Each topic has one package directly under the root; there are no `utils` sub-packages. Static helper classes must end in `Utils`.

`ResourceUtils` takes a path relative to the `resources` root, such as `prompts/a.md`. `find...` methods return an `Optional`; `get...` methods throw `IllegalArgumentException` when the resource is missing.

Demo programs live in `java-sample` (`java-core`), not here.

Schema metadata extraction lives in [`tool-db-schema-core`](../../../tool/tool-core/tool-db-schema-core/README.md).
