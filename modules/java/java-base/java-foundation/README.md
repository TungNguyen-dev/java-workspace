# java-foundation

General purpose Java utility library without third-party dependencies. Root package: `tungnn.tutor.java.foundation`.

| Package | Content |
| --- | --- |
| `collection` | `CollectionUtils`, `MapUtils`, `ChunkUtils` |
| `lang` | `ObjectUtils`, `NumberUtils` |
| `string`, `regex` | `StringUtils`, `RegexUtils` |
| `stream` | `StreamUtils` |
| `time` | `DateTimeUtils` |
| `codec`, `security` | `EncodingUtils` (Base64, hex, URL), `HashUtils`, `RandomUtils` |
| `io` | `FileUtils`, `FileNameUtils`, `ZipUtils`, `DirectoryTreeUtils`, `ResourceUtils`, `IoStreamUtils` |
| `jdbc` | `JdbcUtils`, `JdbcParameters`, schema metadata extractors for PostgreSQL and Oracle |
| `multithread` | `ThreadUtils`, `ConcurrentUtils` |
| `net` | `HttpUtils`, `SocketUtils` |
| `reflection` | `ReflectionUtils`, `BeanPropertyParserUtils`, `ReflectionScope`, `BeanPropertyScope` |

Each topic has one package directly under the root; there are no `utils` sub-packages. Static helper classes must end in `Utils`.

Demo programs live in `java-sample` (`java-core`), not here.
