# Plan: tách các demo `spring-projects` thành 4 lớp DDD

> Trạng thái: Done · Cập nhật: 2026-12-31 · Module: `modules/spring/spring-projects`

## Context

Mỗi demo đang để mọi class trong một package (`spring-file-import` có 27 class). Cần chia theo lớp tham khảo Domain-driven design, áp dụng cho **tất cả demo** trong `spring-projects`, ở mức **4 lớp**, không hexagonal. Đây là refactor thuần: không đổi endpoint, cổng, config, template hay hành vi.

## Hướng làm

Quy tắc đầy đủ nằm ở [Tầng DDD](../sdlc/spring-demo.md#tầng-ddd). Mỗi module có `LayerDependencyTest` dùng ArchUnit (`archunit.version` trong `modules/spring/spring-projects/pom.xml`).

Ví dụ `spring-file-import`: `domain` (`Product`, `ImportJob`, các repository, converter), `application` (`ImportService`, `ProductService` mới, `ImportParser`, `RowValidator`), `infrastructure` (parser CSV, XLSX, JSON), `interfaces` (controller, exception handler).

## Các bước

### Phase 1: nền và demo mẫu

Branch `refactor/spring-ddd-foundation`, base `master`.

- ArchUnit (test scope) trong `spring-projects/pom.xml`; kiểm tra nó đọc được class Java 25 và fail đúng khi vi phạm.
- Quy tắc vào `docs/sdlc/spring-demo.md` và `spring-projects/README.md`; plan này và index.
- Refactor `spring-data-jpa` làm mẫu (sửa FQCN trong JPQL constructor expression).

> **Comment (2026-12-31, from Phase 1):** ArchUnit 1.5.1 đọc được class Java 25. `LayerDependencyTest` có thêm quy tắc package gốc chỉ chứa `*Application` (và `package-info`, vì ArchUnit cũng import class này). Quy tắc `interfaces` cấm cả repository của Spring Data và mọi `*Template` của `org.springframework`, trừ `UriTemplate`.

### Phase 2: chạy song song sau Phase 1

Base `refactor/spring-ddd-foundation`, mỗi task chỉ sửa trong module của mình.

| Branch | Module | Class mới |
| --- | --- | --- |
| `refactor/spring-ddd-messaging` | amqp, kafka, data-redis | `MessageService`, `OrderService`, `RedisService` |
| `refactor/spring-ddd-small` | batch, integration, security, vault | `ImportJobService`, `TokenService`, `SecretService` |
| `refactor/spring-ddd-file-import` | file-import | `ProductService` |
| `refactor/spring-ddd-keycloak` | keycloak api, web | `UserAdminService`, port `DemoApi` |

Merge Phase 1 trước, rồi rebase từng branch Phase 2 lên `master` và merge. Sau cùng đóng plan.

## Verification

```bash
mvn -pl <module đã sửa> -am verify      # Docker phải chạy cho Testcontainers
mvn fmt:format
mvn -pl modules/workspace-rules -am test
mvn -B -ntp verify                      # toàn repo, sau khi gộp đủ các branch
```

## Rủi ro

- Kafka và Redis: dữ liệu cũ trong compose local lưu tên class cũ nên có thể không đọc được; xóa volume hoặc `FLUSHDB` trước khi chạy tay. `spring.json.trusted.packages` của Kafka phải đổi sang package `domain`.
- Một số chỗ chấp nhận chưa thuần DDD vì sửa sẽ đổi chữ ký hoặc hành vi: `ImportService` dùng `MultipartFile`, `EntityManager`; `ImportFileException` giữ `HttpStatus`.

## Kết quả

- Phase 1 đã merge ở PR #74, ArchUnit 1.5.1 đọc được class Java 25.
- Phase 2 đã merge ở PR #75 (file-import), #76 (batch, integration, security, vault), #77 (amqp, kafka, data-redis) và #79 (keycloak).
- Ngoài các ngoại lệ đã nêu, `ImportService` vẫn ném `ResponseStatusException` từ lớp `application` để giữ nguyên hành vi.
- Chưa chạy tay các demo sau refactor, trừ `spring-file-import` (upload CSV).
