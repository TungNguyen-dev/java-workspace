# Quyết định thiết kế (ADR)

> Trạng thái: Active · Cập nhật: 2026-12-21 · Module: toàn workspace

Chỉ ghi các quyết định đã có lý do được ghi lại ở nơi khác (commit, README, comment trong code). Mỗi ADR dẫn nguồn. Quyết định chưa có lý do ghi lại thì không viết ADR cho tới khi người quyết định bổ sung.

| ADR | Quyết định | Trạng thái |
| --- | --- | --- |
| [0001](0001-no-spring-ai-auto-configuration.md) | Dựng `ChatModel` thủ công, không dùng auto-config của Spring AI | Accepted |
| [0002](0002-spring-ai-session-memory.md) | Hội thoại nhiều lượt dùng Session Memory, không dùng `ChatMemory` | Accepted |
| [0003](0003-logging-resource-only.md) | `java-logging` cung cấp đầy đủ logging (backend Log4j2 và config) | Accepted |
| [0004](0004-plugin-classloader-rules.md) | Quy tắc classloader cho plugin Dev Desk | Accepted |
| [0005](0005-shared-testing-module.md) | Module `java-testing` dùng chung cho test | Accepted |
| [0006](0006-module-layers.md) | Phụ thuộc module chỉ đi xuống từng lớp | Accepted |

Template: [../templates/adr.md](../templates/adr.md).
