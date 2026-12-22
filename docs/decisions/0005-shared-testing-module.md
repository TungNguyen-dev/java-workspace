# 0005. Module `java-testing` dùng chung cho test

> Trạng thái: Accepted · Cập nhật: 2026-12-21 · Module: `modules/java/java-base/java-testing`, `pom.xml`

## Bối cảnh

Test dependencies (JUnit, AssertJ, Mockito) chỉ khai báo ở root `pom.xml`. Các module Spring Boot (`spring-core`, `tool-crawler`, `tool-document-translation`) không kế thừa root nên không dùng chung được. Helper test như `StubServer` nằm kẹt trong `java-ai-usage` (nay đã gộp vào `java-ai`).

## Quyết định

Tạo `java-testing` theo kiểu `java-logging`: jar không có parent, chứa test dependencies, test config (`junit-platform.properties`, `log4j2-test.xml`) và helper (`StubServer`, `FixtureUtils`). Root pom kéo vào với scope `test`; module Spring Boot tự khai báo.

## Lý do

Một nơi duy nhất để đổi version test stack và cấu hình test; module Spring Boot dùng lại được helper.

## Hệ quả

- Module mới kế thừa root có sẵn test stack; không khai báo lại JUnit/AssertJ/Mockito trong pom con.
- Không thêm `junit-platform.properties` hay `log4j2-test.xml` riêng vào module con.
- `java-testing` kế thừa `java-base-starter`, không kế thừa root: root phụ thuộc `java-testing` nên kế thừa root sẽ tạo vòng lặp.
- Surefire `-Dnet.bytebuddy.experimental=true` vẫn cấu hình ở pom của từng project, vì không đóng gói được vào jar.

## Nguồn

- `modules/java/java-base/java-testing/README.md`, `pom.xml` ở root
