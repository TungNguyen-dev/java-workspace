# Plan: Refactor package `jdbc` của `java-foundation`

> Trạng thái: Done · Cập nhật: 2026-12-31 · Module: `modules/java/java-base/java-foundation`, `modules/tool/tool-core/tool-db-schema-core`, `modules/java/java-infra/java-component/java-jasper`, `modules/java/java-infra/java-component/java-liquibase`, `modules/java/java-core/java-sample`

## Context

Package `tungnn.tutor.java.foundation.jdbc` còn alias cũ, `executeQuery` trả `ResultSet` đang mở (dễ leak), `getConnection` trùng `ConnectionUtils.open`, và `ConnectionUtils` gộp ba việc. Mục tiêu: chuẩn hoá API, xoá phần cũ, thêm `queryOne`/`queryValue`, transaction, generated keys, `DataSource`, query options và stream.

`JdbcUtils`, `JdbcParameters`, `RowMapper` chưa có nơi gọi ngoài test; chỉ `ConnectionUtils`, `ConnectionConfig`, `JdbcException` được ba app dùng.

## Phân công

| Phase | Slot | Branch | Base |
| --- | --- | --- | --- |
| 1 | `java-workspace-2` | `refactor/jdbc-connection-split` | `master` |
| 2 | `java-workspace-3` | `refactor/jdbc-utils-api` | branch Phase 1 (không chờ merge) |

Chạy nối tiếp vì Phase 2 cần kết quả Phase 1. Phase 3 làm trên cùng slot và branch với Phase 2 (để code cũ được chuyển đi trong cùng PR xoá nó). PR: Phase 1 một PR, Phase 2 và 3 một PR; merge theo thứ tự, rebase và retarget PR của Phase 2 về `master`.

## Phase 1: tách connection

- `ConnectionConfig`: record top-level `(url, user, password, schema)`; `toString()` che password, kể cả password nằm trong URL.
- `ConnectionArgsUtils`: `USAGE`, `parse(...)`, `readPassword(...)` chuyển từ `ConnectionUtils`, giữ nguyên hành vi và message.
- `ConnectionUtils`: chỉ còn `open(ConnectionConfig)`. Message và cause của lỗi đều đã che password.
- `JdbcUrlUtils` (package-private): `maskPassword(url)` cho tham số `password=`/`pwd=`, dạng `user:pass@host` và Oracle `user/pass@`.
- `JdbcException`: thêm constructor `(message)`, `sqlState()`, `vendorCode()`.
- Xoá `JdbcUtils.getConnection`.
- Sửa `DbSchemaApp` (và test), `JasperReportApp`, `LiquibaseGenerateChangeLog`; README của `java-foundation`.
- Test: `ConnectionArgsUtilsTest`, `ConnectionConfigTest`, `ConnectionUtilsTest`, `JdbcUrlUtilsTest`, `JdbcExceptionTest`.
- Lưu plan vào `docs/plans/2026-12-30-jdbc-refactor.md` (`Active`) và thêm vào `docs/plans/README.md`.

> **Comment (2026-12-31, from Phase 1):** `ConnectionUtils.open` che password theo URL và chuỗi password đã biết; khi message không đổi thì giữ nguyên `SQLException` gốc, nên cause lồng sâu hơn (`getCause`, `getNextException`) của exception gốc không được kiểm tra. `JdbcException` cố ý không có overload nhận `SQLException`, vì `new JdbcException("...", null)` trong `DbSchemaAppTest` sẽ mơ hồ; Phase 2 không nên thêm.
> Verification: `mvn -B -ntp verify` không chạy được các test cần Docker image (`spring-cache`, `spring-data-jpa`, `spring-data-redis`, `spring-batch`, `spring-kafka`, `spring-amqp`, `spring-vault`); phần còn lại pass, gồm `LayerRulesTest`. Chưa chạy lại jar `tool-db-schema-core`.

## Phase 2: API của `JdbcUtils`

```java
query(conn, sql, params, mapper [, QueryOptions])            // List<T>
queryOne(conn, sql, params, mapper)                          // Optional<T>
queryValue(conn, sql, params, Class<T>)                      // Optional<T>
stream(conn, sql, params, mapper [, QueryOptions])           // Stream<T>
executeUpdate(conn, sql, params)                             // int
executeBatch(conn, sql, List<JdbcParameters>)                // int[]
insertReturningKeys(conn, sql, params, keyMapper, String... keyColumns)  // List<K>
withConnection(dataSource, work)
inTransaction(conn | dataSource, work)
```

- Xoá `executeQuery`, `executeDMLQuery`, `executeBulkDMLQuery`.
- Kiểu mới: `QueryOptions(fetchSize, queryTimeout)`, `ConnectionCallback<T>`.
- `JdbcParameters`: thành `record(List<Object> values)`, bỏ `Parameter(pos, type, value)`; có `of`, `none`, `typed(SQLType, value)`.
- `JdbcUtils` không đóng `Connection` của caller. `queryOne` ném lỗi khi có hơn một dòng.
- `stream`: lazy, tự đóng khi hết dòng hoặc lỗi; caller vẫn dùng try-with-resources.
- `inTransaction`: commit; rollback với mọi `Throwable` (lỗi rollback vào suppressed); khôi phục auto-commit. Nếu auto-commit đang tắt thì **tham gia transaction của caller**, không commit hay rollback.
- Message lỗi có SQLState, vendor code, `getNextException()` và SQL cắt ở 200 ký tự.
- `package-info.java` và section `## jdbc` trong README: sở hữu tài nguyên, transaction, lưu ý PostgreSQL (fetch size chỉ có tác dụng khi auto-commit tắt), MySQL (`useCursorFetch=true`), Oracle (generated keys phải truyền `keyColumns`).
- Test: `JdbcUtilsTest` (Mockito), `JdbcParametersTest`, `JdbcUtilsH2Test` mới với H2 thêm vào **test scope** của `java-foundation`.

## Phase 3: chuyển phần minh hoạ của method cũ sang `java-sample`

Package `tungnn.tutor.java.core.sample.jdbc`. Sample dùng JDBC thuần trên H2, mỗi method cũ về đúng sample theo chủ đề; phần đã có thì không chép lại.

| Method bị xoá | Nơi nhận | Việc cần làm |
| --- | --- | --- |
| `executeQuery` (trả `ResultSet` mở, `closeOnCompletion`) | `StatementSample` | Thêm method minh hoạ: trả `ResultSet` cho caller, đóng `ResultSet` thì `Statement` đóng theo; lỗi khi execute thì đóng `Statement` |
| `executeDMLQuery` | `StatementSample` | Đã có insert/update/delete bằng `PreparedStatement`, không thêm |
| `executeBulkDMLQuery` | `BatchSample` | Đã có batch insert và rollback, không thêm |
| `getConnection` | `ConnectionSample` | Đã có `DriverManager` và `DataSource`, không thêm |

- Sửa README của `java-sample` (dòng `StatementSample`).
- Sửa lỗi docs từ PR #54: `jdbc.MetadataExtractorDemo` đã bị gỡ ở PR #26, nên `DB_URL`, `DB_USER`, `DB_PASS` không còn ai đọc. Xoá câu nhắc trong README `java-sample`, dòng `DB_*` trong `docs/guides/configuration.md`, khối Database trong `.env.example`.
- Plan chuyển `Done`, điền "Kết quả", cập nhật index.

## Lưu ý

- Phá vỡ API (`refactor(jdbc)!`).
- Che password là best-effort theo các dạng URL đã biết.
- Fetch size của PostgreSQL không kiểm tra được bằng unit test.
- Không đụng `java-aws/.../eventbridge/ConnectionUtils.java` (trùng tên, không liên quan).

## Verification

```bash
mvn fmt:format
mvn -B -ntp verify    # gồm LayerRulesTest của workspace-rules
mvn -pl modules/java/java-core/java-sample -am install
mvn -pl modules/java/java-core/java-sample dependency:build-classpath -Dmdep.outputFile=target/classpath.txt
(cd modules/java/java-core/java-sample && java -cp "target/classes:$(cat target/classpath.txt)" tungnn.tutor.java.core.sample.jdbc.StatementSample)
git grep -n -e MetadataExtractorDemo -e 'DB_URL' -- '*.md' .env.example ':!docs/plans'    # không còn
git grep -n -e executeDMLQuery -e executeBulkDMLQuery -e JdbcUtils.executeQuery -e JdbcUtils.getConnection -e JdbcParameters.Parameter -e ConnectionUtils.parse -e ConnectionUtils.ConnectionConfig -- '*.java' '*README.md'   # không còn
```

Chạy lại jar `tool-db-schema-core`: không args thì exit 2; URL sai thì exit 1 và không in password. Nếu Docker chạy thì chạy `PostgresMetadataExtractStrategyLiveIT`.

## Kết quả

- Phase 1: PR #55 (tách connection).
- Phase 2 và 3: PR #56, stacked trên PR #55. Cả hai chưa merge khi ghi kết quả này.
- Ngoài danh sách test trong plan, thêm `QueryOptionsTest`. Trong `StatementSample`, phần minh hoạ gồm `openResultSet()` và `executeQuery(conn, sql)` (private).
- Verification: `mvn -B -ntp verify` pass khi loại `RedisCacheTest`, chạy riêng `RedisCacheTest` cũng pass; các test Docker không chạy được ở Phase 1 nay đã pass. Các live IT bị skip, `PostgresMetadataExtractStrategyLiveIT` chưa chạy. `StatementSample` chạy đúng; jar `tool-db-schema-core` trả exit 2 khi không có args, exit 1 khi URL sai và không in password.
- Chưa kiểm tra trên PostgreSQL, MySQL, Oracle thật (fetch size, generated keys, `getObject(Class)`).

> **Comment (2026-12-31, from Phase 2):** Lệch plan ở `inTransaction`: khi rollback lỗi thì không khôi phục auto-commit, vì theo JDBC đổi auto-commit giữa transaction sẽ commit phần dở dang. Lỗi rollback vẫn nằm trong suppressed của lỗi gốc, auto-commit để ở trạng thái tắt và caller nên bỏ connection đó. Biến thể `DataSource` vẫn đóng connection; pool có thể commit hoặc rollback khi đóng tuỳ cấu hình.

> **Comment (2026-12-31, sau PR #56):** `ConnectionConfig`, `ConnectionArgsUtils`, `JdbcUrlUtils` được lồng vào `ConnectionUtils`; `JdbcParameters`, `QueryOptions` lồng vào `JdbcUtils`. Hành vi không đổi.
