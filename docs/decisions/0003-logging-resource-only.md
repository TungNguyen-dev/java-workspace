# 0003. `java-logging` chỉ chứa resource, backend Log4j2 ở root pom

> Trạng thái: Accepted · Cập nhật: 2026-12-06 · Module: `modules/java-logging`, `pom.xml`

## Bối cảnh

Các module cần cấu hình logging chung (`log4j2.xml`).

## Quyết định

`java-logging` chỉ chứa resource dùng chung (`log4j2.xml`). Backend Log4j2 (`log4j-core`, `log4j-slf4j2-impl`) khai báo trong dependencies của root `pom.xml`, và `java-logging` cũng được kéo vào từ root.

## Lý do

Chưa được ghi lại. Commit chỉ có tiêu đề, không có phần giải thích. Nếu cần ADR đầy đủ, người quyết định bổ sung lý do vào mục này.

## Hệ quả

- Module mới kế thừa root pom sẽ có sẵn backend logging; không thêm Log4j2 vào pom con.
- Module không kế thừa root (nếu có) phải tự khai báo backend.

## Nguồn

- commit `28b5e38` (refactor(logging): make java-logging resource-only and move Log4j2 backend to root pom)
- `modules/java-logging/README.md`, `pom.xml` ở root
