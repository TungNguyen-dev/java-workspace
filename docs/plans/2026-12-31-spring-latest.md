# Plan: Chuẩn hoá thư viện Spring lên bản GA mới nhất

> Trạng thái: Active · Cập nhật: 2026-12-31 · Module: `modules/java/java-base/java-base-starter`, `modules/java/java-infra`, `modules/tool`, `modules/spring`

## Context

Version Spring Boot, Spring AI, Jackson và MCP SDK bị khai báo lặp ở nhiều pom và lệch nhau (`modules/spring/spring-core` còn ở Spring Boot 4.1.1). Mục tiêu: dùng bản GA mới nhất, mỗi version chỉ khai báo một lần, không dùng milestone hay RC.

| Thư viện | Phiên bản |
| --- | --- |
| Spring Boot | 4.2.1 |
| Spring AI | 2.1.1 |
| MCP SDK | 2.2.1 |
| Jackson / Jackson 2 BOM | 3.1.9 / 2.21.9 (bản Spring Boot 4.2.1 quản lý) |

## Hướng làm

- `java-base-starter` giữ `spring-boot.version`, `spring-ai.version`, `jackson.version`, `jackson2.version`, `mcp-sdk.version`; bỏ bản lặp và các literal ở `java-infra`, `tool-core`, `tool-dev-desk`, `tool-doc-trans-core`, `java-jackson`. `slf4j.version` lên 2.0.20 cho khớp Spring Boot.
- `spring-core` dùng parent 4.2.1, bỏ override `log4j2.version`, `slf4j.version`.
- `spring-ai-agent` kế thừa lại `spring-core`.
- Giữ `spring-vault.version` 4.1.2, `spring-ai-agent.version` 0.8.1.
- `spring-amqp` đổi sang `spring-boot-starter-rabbitmq`: từ Spring Boot 4.2, `spring-boot-starter-amqp` là AMQP 1.0 chung.

## Các bước

1. Sửa pom
2. Đối chiếu release notes Spring Boot 4.2
3. Cập nhật tài liệu
4. Build, test, chạy thử Dev Desk

## Verification

`mvn -B -ntp clean install -DskipTests`, `mvn -B -ntp verify`, `verify` riêng cho `spring-core`, `spring-boot`, `spring-projects`, `spring-ai-agent`, `dependency:tree` của `tool-dev-desk-app`, chạy thử Dev Desk.

## Kết quả

- Đã làm đủ các bước trên; chờ merge.
- Lệch plan: đổi starter của `spring-amqp` (bắt buộc để build); không đổi code Java hay cấu hình.
- Đã đối chiếu release notes trên wiki công khai; không có property nào đang dùng bị xoá hay đổi tên. Không chạy `spring-boot-properties-migrator`.
- `mvn -B -ntp verify`: 1849 test pass, không skip. `verify` riêng cho `spring-core`, `spring-boot`, `spring-projects`, `spring-ai-agent` đều pass.
- Dev Desk chạy ở cổng 8082 với dữ liệu tách riêng: 11 plugin nạp được, `/mcp` liệt kê và gọi được tool.
- Chưa kiểm tra: gọi LLM thật, `LiveIT`, các demo Spring chạy bằng tay, giao diện Dev Desk trên trình duyệt.
- Còn lại: `jackson-annotations` 2.22 vẫn ghi trực tiếp ở `plugin-document-converter` (pin riêng cho Tika, khác bản BOM).
