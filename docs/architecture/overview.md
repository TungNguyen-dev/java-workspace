# Kiến trúc tổng quan

> Trạng thái: Active · Cập nhật: 2026-12-06 · Module: toàn workspace

Workspace là một multi-module Maven (`java-workspace`, JDK 25). Package root của code là `tungnn.tutor.java.*`. Sơ đồ dưới đây dựng từ các `<artifactId>` nội bộ trong `pom.xml` của từng module; khi thêm hoặc đổi phụ thuộc module, cập nhật sơ đồ này.

## Các tầng

| Tầng | Module | Vai trò |
| --- | --- | --- |
| Nền | `java-logging` | Resource dùng chung (`log4j2.xml`). Backend Log4j2 ở root pom, xem [ADR 0003](../decisions/0003-logging-resource-only.md) |
| Nền | `java-testing` | Test dependencies, test config và helper dùng chung (`StubServer`, `FixtureUtils`), xem [ADR 0005](../decisions/0005-shared-testing-module.md) |
| Thư viện | `java-core/*`, `java-infra/*` | Mẫu ngôn ngữ, tiện ích (`java-lib`) và wrapper quanh thư viện/dịch vụ bên thứ ba. Mỗi submodule của `java-infra` là một thư viện độc lập |
| Core của tool | `java-tool/*` | Logic của từng tool, một số chạy được như jar (`-all` shaded jar) |
| Ứng dụng | `tool-dev-desk`, `tool-crawler`, `tool-document-translation` | Ứng dụng Spring Boot lưu trữ hoặc gọi các core tool |
| Ngoài cây Maven | `tools/`, `storage/`, `docs/` | Script chạy/đóng gói, dữ liệu vào/ra cục bộ, tài liệu |

Module `java-benchmark` (JMH) và `spring-core` (mẫu Spring Boot) đứng riêng, không là phụ thuộc của module nào khác.

## Sơ đồ phụ thuộc

```mermaid
flowchart TD
    subgraph infra[java-infra]
        claude[java-claude-code]
        ai[java-ai]
        embed[java-embedding]
        doc[java-document]
        sel[java-selenium]
        obs[java-obsidian]
        jackson[java-jackson]
        csv[java-csv]
        mail[java-mail]
        aws[java-aws]
        ini[java-ini]
    end

    ai --> claude
    embed --> ai
    embed --> doc
    obs --> jackson
    aws --> ini

    subgraph core[java-tool]
        dt[tool-document-translation-core]
        tc[tool-text-correction-core]
        med[tool-med-doc-trans-core]
        cit[tool-citation-check-core]
        cr[tool-crawler-core]
        fin[tool-personal-finance-core]
        todo[tool-todo-task-core]
        usage[tool-ai-usage-core]
    end

    usage --> ai
    dt --> ai
    dt --> doc
    tc --> ai
    tc --> doc
    med --> dt
    med --> tc
    med --> ai
    med --> claude
    cit --> doc
    cr --> ai
    cr --> sel
    cr --> obs
    fin --> ai
    fin --> mail
    fin --> sel

    subgraph desk[tool-dev-desk]
        api[tool-dev-desk-api]
        dcore[tool-dev-desk-core]
        app[tool-dev-desk-app]
        plugins[plugin-*]
    end

    dcore --> api
    app --> dcore
    plugins --> api
    plugins --> usage
    plugins --> dt
    plugins --> tc
    plugins --> med
    plugins --> cit
    plugins --> cr
    plugins --> doc
    plugins --> sel

    crawlerapp[tool-crawler-app] --> cr
    transapp[tool-document-translation-app] --> dt
```

Cách đọc:

- Mũi tên `A --> B` nghĩa là A phụ thuộc B. Sơ đồ chỉ vẽ các cạnh chính, không vẽ mọi phụ thuộc vào `java-lib`, `java-jackson`, `java-csv`.
- Mọi submodule của `java-infra` kế thừa `java-lib` (từ `java-core`) qua pom cha.
- `app` của Dev Desk không phụ thuộc trực tiếp vào plugin: plugin được nạp lúc runtime từ zip, xem [../subsystems/dev-desk.md](../subsystems/dev-desk.md).
- Mỗi `plugin-*` chỉ phụ thuộc `tool-dev-desk-api` và core tool của nó. Bảng đầy đủ plugin ở [README Dev Desk](../../modules/tool-dev-desk/README.md#plugins).

## Ba nhánh ứng dụng

| Ứng dụng | Cách chạy | Dùng core nào |
| --- | --- | --- |
| Dev Desk (`tool-dev-desk-app`) | Web UI, plugin nạp lúc runtime | Mọi core tool qua plugin |
| `tool-crawler-app` | Spring Boot (Spring Shell) | `tool-crawler-core` |
| `tool-document-translation-app` | Spring Boot REST | `tool-document-translation-core` |

Một số core cũng chạy độc lập như CLI: `tool-med-doc-trans-core`, `tool-citation-check-core`, `tool-todo-task-core`, `tool-personal-finance-core`. Lệnh chạy: [tools/README.md](../../tools/README.md).

## Luồng LLM xuyên suốt

Hầu hết tool gọi LLM đều đi qua `java-ai`: cấu hình provider đọc từ môi trường (`LlmEnvConfig`), `LlmProvider` chọn factory, factory dựng `ChatModel`, `SpringAiLlmClient` bọc lại. Chi tiết: [../subsystems/java-ai.md](../subsystems/java-ai.md). `java-claude-code` là đường riêng cho Claude qua Anthropic Java SDK (prompt caching, token counting), đồng thời giữ phần gọi tiến trình Claude Code CLI mà `java-ai` bọc lại.
