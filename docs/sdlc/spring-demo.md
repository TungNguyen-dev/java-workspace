# SDLC: Demo Spring

> Trạng thái: Active · Cập nhật: 2026-12-31 · Module: `modules/spring/spring-core`, `modules/spring/spring-boot`, `modules/spring/spring-projects`

## Phạm vi

Mỗi submodule của `modules/spring/spring-core`, `modules/spring/spring-boot` và `modules/spring/spring-projects` là một ứng dụng Spring Boot chạy được, minh họa một Spring project (`spring-web`, `spring-data-jpa`, `spring-kafka`, `spring-security`, ...). Chúng dùng chung parent `modules/spring/spring-core/pom.xml` (Spring Boot 4.1.1), đứng riêng và không là phụ thuộc của module nào khác. Mục đích là học và làm mẫu, không phải sản phẩm.

## Các pha

Phần chung: [README SDLC](README.md). Loại này không có release và không có vận hành.

| Pha | Khác biệt của loại này |
| --- | --- |
| Yêu cầu | Một demo một Spring project, nêu rõ hành vi cần chứng minh (ví dụ: retry topic và dead letter topic của Kafka) |
| Thiết kế | Chọn hạ tầng cần thiết (Postgres, Redis, Kafka, RabbitMQ) và cổng. Cổng cấp theo bảng ở [README spring-core](../../modules/spring/spring-core/README.md), [spring-boot](../../modules/spring/spring-boot/README.md), [spring-projects](../../modules/spring/spring-projects/README.md), mỗi demo một cổng, không trùng giữa cả ba nhóm |
| Code | Module `spring-<tên>` kế thừa `modules/spring/spring-core/pom.xml` (hoặc pom nhóm `spring-boot`, `spring-projects`), khai báo test dependencies riêng (không kế thừa root nên không có sẵn `java-testing`, xem [ADR 0005](../decisions/0005-shared-testing-module.md)). Khai báo lại `java-logging` với `<optional>false</optional>` nếu cần log |
| Test | Test cần hạ tầng dùng Testcontainers, nên Docker phải chạy. `mvn install -DskipTests` rồi `mvn -f modules/spring/spring-core/pom.xml verify` (tương tự `spring-boot`, `spring-projects`) |
| Build/đóng gói | `mvn install -DskipTests` từ root, không đóng gói riêng |
| Release/triển khai | Không có. Hoàn thành nghĩa là chạy được bằng `mvn -pl modules/<nhóm>/spring-<tên> spring-boot:run` và README mô tả cách thử |
| Vận hành/bảo trì | Nâng Spring Boot ở một chỗ: parent `modules/spring/spring-core/pom.xml`, rồi chạy lại `verify` cho cả nhóm. Demo hỏng sau khi nâng thì sửa hoặc gỡ, không để hỏng |
| Ngừng dùng | Gỡ `<module>` khỏi pom của nhóm và dòng khỏi bảng ở README spring |

## Tầng DDD

Áp dụng cho mọi demo trong `modules/spring/spring-projects`; `spring-core` và `spring-boot` không áp dụng. Chia 4 lớp tham khảo Domain-driven design, không hexagonal. Module mẫu là [spring-data-jpa](../../modules/spring/spring-projects/spring-data-jpa).

| Package | Nội dung |
| --- | --- |
| `<root>.interfaces` | Controller, listener, `@ControllerAdvice` |
| `<root>.application` | Service, port gọi ra ngoài, `@ConfigurationProperties` mà service đọc |
| `<root>.domain` | Entity (được giữ annotation JPA, Validation, `@RedisHash`, Jackson), interface repository, enum, record nghiệp vụ, converter mà entity dùng |
| `<root>.infrastructure` | `@Configuration`, parser, client HTTP/Keycloak, implementation của port |

- Package phẳng, không có package con. Chỉ tạo lớp nào có class. `*Application` ở lại package gốc, ngoài nó package gốc không còn class nào khác. Mỗi package mới có `package-info.java` mô tả một câu.
- Phụ thuộc: `interfaces` → `application`, `domain`; `application` → `domain`; `infrastructure` → `application`, `domain`. Không lớp nào phụ thuộc `interfaces` hoặc `infrastructure`.
- `domain` không dùng `org.springframework.web`, `org.springframework.http`, `org.springframework.boot` hay `jakarta.servlet`.
- `interfaces` không dùng trực tiếp repository, `EntityManager`, `*Template`, `JobOperator`, `JwtEncoder`; đi qua service.
- Tách lớp là refactor thuần: giữ nguyên tên class, endpoint, cổng, file yaml (trừ FQCN), template và JSON. FQCN nằm trong chuỗi (JPQL constructor expression, yaml) phải sửa theo.
- Mỗi module có `LayerDependencyTest` (ArchUnit, khai báo ở `spring-projects/pom.xml`) trong package test gốc. Chép từ module mẫu rồi đổi package, `ROOT` và class `*Application`.
- Unit test đặt cùng package với class được test; test `@SpringBootTest` ở package gốc.

## Definition of Done riêng

- [ ] Có dòng trong bảng ở [README spring-core](../../modules/spring/spring-core/README.md), [spring-boot](../../modules/spring/spring-boot/README.md), [spring-projects](../../modules/spring/spring-projects/README.md) (demo, cổng, hạ tầng) và README riêng của module.
- [ ] Cổng không trùng demo khác.
- [ ] Demo trong `spring-projects` theo [Tầng DDD](#tầng-ddd) và `LayerDependencyTest` pass.
- [ ] Chạy được bằng `spring-boot:run`; hạ tầng cần thiết ghi rõ, kể cả profile (như profile `redis` của `spring-cache`).
- [ ] Test pass với Docker chạy; không phụ thuộc key hay dịch vụ ngoài thật.
- [ ] `mvn -f modules/spring/spring-core/pom.xml verify` (tương tự `spring-boot`, `spring-projects`) pass cho cả nhóm.

## Xem thêm

- [README spring-core](../../modules/spring/spring-core/README.md), [spring-boot](../../modules/spring/spring-boot/README.md), [spring-projects](../../modules/spring/spring-projects/README.md)
- [../guides/testing.md](../guides/testing.md)
