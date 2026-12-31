# java-sample-foundation

Basic language and JDK samples and experiments. Root package: `tungnn.tutor.java.core.sample`.

Each sample is a `<Topic>Sample` class with a `main` method and needs no external server, network or existing file. The socket client/server pairs and the shared memory writer/reader are two processes that talk to each other.

| Package | Sample | Content |
| --- | --- | --- |
| `string` | `StringSample` | `isBlank`, `strip`, `lines`, `repeat` |
| `regex` | `RegexSample` | Finding matches and groups |
| `collection` | `SubListSample` | `List.subList` as a view of the list |
| `stream` | `StreamSample` | `Stream.iterate`, `Predicate.not` |
| `time` | `DateTimeSample` | `java.time` types, temporal interfaces, legacy conversion |
| `io` | `IoStreamSample` | Byte, character and buffered streams on temporary files |
| `concurrency` | `CreateThreadSample` | `Runnable`, `Thread`, `Callable` with `FutureTask` |
| `net` | `HttpClientSample` | `HttpClient` against a local `HttpServer` |
| `net` | `TcpServerSample`, `TcpClientSample` | TCP echo on port `9875` |
| `net` | `UdpServerSample`, `UdpClientSample` | UDP echo on port `9876` |
| `memory` | `SharedMemorySample` | POSIX shared memory through the FFM API (macOS and Linux) |
| `jdbc` | `ConnectionSample` | `DriverManager` and `DataSource` |
| `jdbc` | `StatementSample` | `Statement`, `PreparedStatement`, `CallableStatement`, open `ResultSet` with `closeOnCompletion`, insert/update/delete |
| `jdbc` | `BatchSample` | Batch insert and rollback |
| `jdbc` | `TransactionSample` | Commit, savepoint and rollback |
| `foundation` | `ChunkUtilsSample` | `ChunkUtils`: chunks of lists and maps, lazy chunks of an infinite stream |
| `foundation` | `CollectionUtilsSample` | `CollectionUtils`: grouping, partitioning, set operations |
| `foundation` | `StringUtilsSample` | `StringUtils`: blank handling, truncation, diacritics, case conversion |
| `foundation` | `JdbcUtilsSample` | `JdbcUtils` on H2: `inTransaction`, generated keys, streaming a query |
| `foundation` | `FileUtilsSample` | `FileUtils` on a temporary directory: write, copy, find, delete |
| `foundation` | `HttpUtilsSample` | `HttpUtils` against a local `HttpServer` |
| `foundation` | `CodecSample` | `EncodingUtils` and `HashUtils`: Base64, hex, URL encoding, SHA-256, HMAC |
| `foundation` | `DateTimeUtilsSample` | `DateTimeUtils`: strict parsing, date ranges, time zones |

The JDBC samples, including `JdbcUtilsSample`, run on an in-memory H2 database and create their own tables. The `foundation` package shows the utilities of [`java-foundation`](../../java-base/java-foundation/README.md).

## Running

From an IDE, run the `main` method. From the command line, after building:

```bash
mvn -pl modules/java/java-sample/java-sample-foundation -am install
mvn -pl modules/java/java-sample/java-sample-foundation dependency:build-classpath -Dmdep.outputFile=target/classpath.txt
cd modules/java/java-sample/java-sample-foundation
java -cp "target/classes:$(cat target/classpath.txt)" tungnn.tutor.java.core.sample.jdbc.StatementSample
```

`SharedMemorySample` takes `writer` or `reader`; keep the writer running while the reader starts. Add `--enable-native-access=ALL-UNNAMED` to silence the native access warning.
