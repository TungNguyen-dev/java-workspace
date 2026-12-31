# Plan: demo Spring Boot upload và import file (`spring-file-import`)

> Trạng thái: Active · Cập nhật: 2026-12-31 · Module: `modules/spring/spring-projects/spring-file-import`

## Context

Workspace có các demo Spring nhưng chưa có mẫu upload và import file. Cần một app Spring MVC + JPA trên SQLite, chạy được không cần Docker: upload CSV, Excel (`.xlsx`) hoặc JSON qua trang web (Thymeleaf) hoặc REST, import đồng bộ, báo lỗi từng dòng, lưu lịch sử. Dữ liệu mẫu là `product`, upsert theo `sku`.

## Hướng làm

Một Phase, một PR. Module `spring-file-import` (package `tungnn.tutor.java.spring.fileimport`, cổng 8096), dùng lại `CsvUtils` và `CsvFormatUtils` của `java-csv`. Hành vi, endpoint và giới hạn mô tả ở [README module](../../modules/spring/spring-projects/spring-file-import/README.md).

- Flyway tạo `product`, `import_job`, `import_row_error`; `ddl-auto: validate`; giá lưu dạng cents; id UUID (`@UuidGenerator`) để batch insert được.
- `ImportParser` có ba bản (CSV, XLSX, JSON); `ImportService` đọc hết file rồi mới ghi, mỗi lô 100 dòng một transaction.
- SQLite chỉ có một writer: Hikari `maximum-pool-size: 1`.

## Các bước

1. Module, migration, parser, service, web và REST.
2. Test parser và test tích hợp trên SQLite trong `@TempDir`.
3. README, `layers.properties`, [overview](../architecture/overview.md).

## Verification

```bash
mvn -pl modules/spring/spring-projects/spring-file-import -am fmt:format
mvn -pl modules/spring/spring-projects/spring-file-import -am verify
mvn -pl modules/workspace-rules -am test
mvn -pl modules/spring/spring-projects/spring-file-import -am install -DskipTests
mvn -pl modules/spring/spring-projects/spring-file-import spring-boot:run
```

## Kết quả

Đã làm đủ ba bước trên branch `feat/spring-file-import` (PR #71, chưa merge).

Lệch so với brief:

- XLSX: ô số ở cột `price`, `quantity` đọc giá trị gốc (15 chữ số có nghĩa) thay vì text của `DataFormatter`, vì format của ô (ví dụ `0.00`) sẽ âm thầm làm tròn giá.
- Thêm `server.tomcat.max-swallow-size: 20MB` để client nhận được 413 thay vì bị reset kết nối.
- `ProductRow` giới hạn thêm `name` tối đa 200 ký tự.
- Job bị lỗi cả file vẫn được lưu `FAILED`, kể cả định dạng lạ (`format` để trống); riêng 413 bị chặn trước controller nên không có job.

Hạn chế đã biết:

- Kiểm tra `getLastRowNum` từ chối cả sheet chỉ có dòng trống đã định dạng nằm sau giới hạn.
- File CSV chỉ có header sai và không có dòng dữ liệu được báo là không có dữ liệu, không phải thiếu cột.
