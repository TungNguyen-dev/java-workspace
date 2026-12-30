# Plan: Nhận thông tin kết nối DB qua args và record thay cho env `DB_*`

> Trạng thái: Active · Cập nhật: 2026-12-30 · Module: `modules/java/java-base/java-foundation`, `modules/tool/tool-core/tool-db-schema-core`, `modules/java/java-infra/java-component/java-jasper`, `modules/java/java-infra/java-component/java-liquibase`

## Context

`DbSchemaApp`, `JasperReportApp` và `LiquibaseGenerateChangeLog` đều tự đọc `DB_URL`, `DB_USER`, `DB_PASS` từ env. Mục tiêu là cả ba nhận thông tin kết nối qua args, gói trong một record dùng chung ở `java-foundation`.

## Phân công

Một task, slot `java-workspace-2` (rảnh, ở commit mới nhất), branch `feat/db-connection-args`, giao cho một `slot-coder`, một PR. Các phần phụ thuộc nhau nên không tách song song. `slot-planner` mới chia phần `tool-db-schema-core`; phần `java-foundation`, `java-jasper`, `java-liquibase` được gộp thêm vào cùng task.

## Phase 1: `ConnectionUtils` trong `java-foundation`

File mới `.../foundation/jdbc/ConnectionUtils.java` (`public final class`):

- `record ConnectionConfig(String url, String user, String password, String schema)` lồng bên trong. `url`, `user` bắt buộc; `schema` có thể `null`; `toString()` che `password`.
- `static ConnectionConfig parse(String[] args)` đọc `--url`, `--user`, `--password`, `--schema`. Thiếu giá trị, option lạ, thiếu `--url`/`--user` thì ném `IllegalArgumentException`.
- Không có `--password` thì hỏi ẩn qua `System.console().readPassword(...)` và xoá `char[]` sau khi đọc; không có console thì ném `IllegalStateException` nhắc truyền `--password`. Thêm overload `parse(args, Function<String, char[]> passwordPrompt)` để test.
- `static Connection open(ConnectionConfig)` dùng lại `JdbcUtils.getConnection` (lỗi ném `JdbcException`).
- Hằng `USAGE` cho ba app dùng chung.

Test mới `ConnectionUtilsTest`: đủ option, thiếu `--url`/`--user`, thiếu giá trị, option lạ, password lấy từ prompt, prompt không được gọi khi có `--password`, `toString()` không lộ password.

Cập nhật dòng `jdbc` trong README của `java-foundation`.

> **Comment (2026-12-30, from Phase 1):** Ngoài plan: coi là không có console cả khi `Console.isTerminal()` là `false` (từ JDK 22 stdin bị redirect vẫn có `Console`, nhưng không ẩn được password). `readPassword` là `public` để `DbSchemaApp.run` nhận hàm prompt. Argument lạ được báo mà không in giá trị (chỉ tên option, bỏ phần sau `=`), vì có thể là password gõ sai. `USAGE` chỉ gồm `--url`, `--user`, `--password`; app nào nhận `--schema` thì tự nối thêm, vì `JasperReportApp` không nhận.

## Phase 2: `tool-db-schema-core`

`DbSchemaApp`:

- `main(String[] args)` dùng `ConnectionUtils.parse`; `--help`/`-h` in usage.
- Bỏ `HR` hard-code: truyền `config.schema()` vào `extractor.extract(connection, null, schema)`; `null` thì extractor dùng current schema.
- Tách `run(...)` trả exit code (0 thành công, 1 lỗi chạy, 2 sai cách dùng), nhận hàm mở connection và `PrintStream` để test không cần DB.
- Bắt `JdbcException`, `SQLException`, `MetadataExtractionException`, chỉ in message.

Test mới `DbSchemaAppTest`: exit code và việc truyền config vào hàm mở connection.

## Phase 3: `java-jasper` và `java-liquibase`

Hai module đã có `java-foundation` qua pom cha, không sửa pom.

- `JasperReportApp`: `main(String[] args)` parse ra `ConnectionConfig`; thay `getDBConnection()` bằng `ConnectionUtils.open(config)`, đóng connection bằng try-with-resources. `employee_report.jrxml` query cố định `HR.EMPLOYEES`, nên app **không nhận `--schema`** (truyền vào thì báo lỗi, exit 2), không sửa jrxml.
- `LiquibaseGenerateChangeLog`: `main(String[] args)` tương tự; bỏ `DEFAULT_SCHEMA = "HR"`, chỉ gọi `setDefaultSchemaName` khi có `--schema`. Message lỗi kèm `e.getMessage()`.

Sai args thì cả hai in message, usage và exit 2.

> **Comment (2026-12-30, from Phase 3):** `LiquibaseGenerateChangeLog` vẫn exit `0` khi lỗi lúc chạy (hành vi cũ, plan không yêu cầu đổi). `JasperReportApp` để lỗi chạy ném ra khỏi `main` như trước (exit `1`, có stack trace). Hai app không có `--help`.

## Phase 4: docs

- Lưu plan này thành `docs/plans/2026-12-30-db-connection-args.md` và thêm vào `docs/plans/README.md`.
- README của `tool-db-schema-core` (bảng option, lệnh chạy), `java-jasper`, `java-liquibase`. Ghi rõ `--password` trên command line sẽ lộ trong `ps` và shell history.
- `docs/guides/configuration.md` dòng `DB_*` và comment trong `.env.example`: người dùng còn lại chỉ là `jdbc.MetadataExtractorDemo` của `java-sample`.

## Lưu ý

- Đổi hành vi: `tool-db-schema-core` và `java-liquibase` không còn mặc định schema `HR`; cần thì truyền `--schema HR`.
- `java-sample` vẫn đọc `DB_*`, nằm ngoài phạm vi.

## Verification

```bash
mvn fmt:format
mvn -B -ntp verify
mvn -pl modules/tool/tool-core/tool-db-schema-core -am clean package -DskipTests
java -jar modules/tool/tool-core/tool-db-schema-core/target/tool-db-schema-core-0.0.1-SNAPSHOT-all.jar; echo $?   # usage, 2
java -jar modules/tool/tool-core/tool-db-schema-core/target/tool-db-schema-core-0.0.1-SNAPSHOT-all.jar --url jdbc:postgresql://localhost:1/x --user u --password p; echo $?   # connection error, 1
DB_LIVE_TEST=true mvn -pl modules/tool/tool-core/tool-db-schema-core -am test -Dtest=PostgresMetadataExtractStrategyLiveIT -Dsurefire.failIfNoSpecifiedTests=false   # needs Docker
git grep -nE 'DB_(URL|USER|PASS)' -- modules/tool modules/java/java-infra   # no match
```

`java-jasper` và `java-liquibase` cần DB thật để chạy hết luồng; nếu không chạy được thì báo rõ là mới kiểm tra compile và phần parse args.

## Kết quả

Đã làm đủ bốn Phase trên branch `feat/db-connection-args` (PR #54), chưa merge.

- `mvn fmt:format` và `mvn -B -ntp verify`: pass; `ConnectionUtilsTest` 8 test, `DbSchemaAppTest` 7 test.
- Jar `-all`: không có args thì usage, exit `2`; port 1 thì lỗi connection, exit `1`; thiếu `--password` khi stdin không phải terminal thì exit `2`; `--help` thì exit `0`.
- `PostgresMetadataExtractStrategyLiveIT` (Docker): 9 test pass.
- `git grep` `DB_(URL|USER|PASS)` trong `modules/tool`, `modules/java/java-infra`: không còn.
- `java-jasper`, `java-liquibase`: chỉ kiểm tra compile, phần parse args và lỗi connection; chưa chạy với DB thật.
- Chưa thử gõ password trên terminal thật.
