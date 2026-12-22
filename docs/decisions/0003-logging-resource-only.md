# 0003. `java-logging` cung cấp đầy đủ logging (backend Log4j2 và config)

> Trạng thái: Accepted · Cập nhật: 2026-12-21 · Module: `modules/java/java-base/java-logging`, `pom.xml`

## Bối cảnh

Các module cần logging chung. Trước đây `java-logging` chỉ chứa `log4j2.xml`, còn `log4j-core` và `log4j-slf4j2-impl` khai báo trực tiếp, `optional`, ở root pom (commit `28b5e38`). Khai báo trực tiếp này đè lên bản do `spring-boot-starter-log4j2` kéo vào, nên `spring-boot-maven-plugin` loại backend khỏi executable jar của `tool-dev-desk-app` và app không ghi log.

## Quyết định

`java-logging` chịu trách nhiệm đầy đủ: khai báo `log4j-core`, `log4j-slf4j2-impl` (scope `runtime`) và chứa `log4j2.xml`. Root pom chỉ kéo `java-logging` vào (`runtime`, `optional`) và không khai báo backend.

## Hệ quả

- Có `java-logging` là có đủ logging, kể cả module không kế thừa root pom.
- Module Spring Boot chạy được và kế thừa root pom phải khai báo lại `java-logging` với `<optional>false</optional>`.
- `log4j2.version` khai báo một lần ở `java-base-starter`, pom cha của root pom và `java-logging`.

## Nguồn

- `modules/java/java-base/java-logging/pom.xml`, `modules/java/java-base/java-logging/README.md`, `pom.xml` ở root
