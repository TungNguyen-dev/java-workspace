# java-foundation

General purpose Java utility library without third-party dependencies. Every utility sits directly in the root package `tungnn.tutor.java.foundation`; the only sub-package is `jdbc.extractor`.

| Topic | Classes |
| --- | --- |
| Collections | `CollectionUtils`, `MapUtils`, `ChunkUtils`, `StreamUtils` |
| Values | `ObjectUtils`, `NumberUtils`, `StringUtils`, `RegexUtils`, `DateTimeUtils` |
| Encoding and security | `EncodingUtils` (Base64, hex, URL), `HashUtils`, `RandomUtils` |
| IO | `FileUtils`, `FileNameUtils`, `ZipUtils`, `DirectoryTreeUtils`, `ResourceUtils`, `IoStreamUtils` |
| Concurrency | `ThreadUtils`, `ConcurrentUtils` |
| Network | `HttpUtils`, `SocketUtils` |
| Reflection | `ReflectionUtils` (scope: `ReflectionScope`), `BeanPropertyParserUtils` (scope: `BeanPropertyScope`) |
| JDBC | `JdbcUtils` (parameters: `JdbcParameters`) |
| `jdbc.extractor` | Schema metadata extractors for PostgreSQL and Oracle |

Static helper classes must end in `Utils`. Types that support a `*Utils` class are named after it (`JdbcParameters`, `ReflectionScope`).

Demo programs live in `java-sample` (`java-core`), not here.
