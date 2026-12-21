# Kiến trúc tổng quan

> Trạng thái: Active · Cập nhật: 2026-12-19 · Module: toàn workspace

Workspace là một multi-module Maven (`java-workspace`, JDK 25). Package root của code là `tungnn.tutor.java.*`. Sơ đồ dưới đây dựng từ các `<artifactId>` nội bộ trong `pom.xml` của từng module; khi thêm hoặc đổi phụ thuộc module, cập nhật sơ đồ này.

## Các tầng

| Tầng | Module | Vai trò |
| --- | --- | --- |
| Nền | `java-logging` | Backend Log4j2 và `log4j2.xml` dùng chung, xem [ADR 0003](../decisions/0003-logging-resource-only.md) |
| Nền | `java-testing` | Test dependencies, test config và helper dùng chung (`StubServer`, `FixtureUtils`), xem [ADR 0005](../decisions/0005-shared-testing-module.md) |
| Thư viện | `java-core/*`, `java-infra/*` | Mẫu ngôn ngữ, tiện ích (`java-lib`) và wrapper quanh thư viện/dịch vụ bên thứ ba. Mỗi submodule của `java-infra` là một thư viện độc lập |
| Core và workflow của tool | `tool-core/*` | Logic của từng tool: `-core` làm một việc, `-workflow` ghép nhiều core. Một số chạy được như jar (`-all` shaded jar). Chỉ phụ thuộc `java-core`/`java-infra`, không phụ thuộc `tool-dev-desk` hay ứng dụng nào |
| Ứng dụng | `tool-dev-desk` | Ứng dụng Spring Boot lưu trữ các core tool qua plugin |
| Ngoài cây Maven | `tools/`, `storage/`, `docs/` | Script chạy/đóng gói, dữ liệu vào/ra cục bộ, tài liệu |

Module `java-benchmark` (JMH) và các module `modules/spring-core`, `modules/spring-boot`, `modules/spring-projects` (demo Spring) đứng riêng, không là phụ thuộc của module nào khác.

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
        pipe[java-pipeline]
    end

    ai --> claude
    embed --> ai
    embed --> doc
    obs --> jackson
    aws --> ini

    subgraph core[tool-core]
        dt[tool-doc-trans-core]
        tc[tool-text-correction-core]
        med[tool-doc-trans-tcm-core]
        cit[tool-citation-check-core]
        cr[tool-crawler-core]
        pc[tool-price-compare-core]
        fin[tool-finance-sync-core]
        todo[tool-todo-core]
        usage[tool-ai-usage-core]
        hist[tool-ai-history-core]
    end

    usage --> ai
    hist --> ai
    hist --> jackson
    dt --> ai
    dt --> doc
    tc --> ai
    tc --> doc
    med --> dt
    med --> tc
    med --> ai
    med --> claude
    med --> pipe
    cit --> doc
    cr --> ai
    cr --> sel
    cr --> obs
    fin --> ai
    fin --> mail
    fin --> sel
    pc --> cr
    pc --> ai
    pc --> jackson
    pc --> csv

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
    plugins --> ai
    plugins --> dt
    plugins --> tc
    plugins --> med
    plugins --> cit
    plugins --> cr
    plugins --> pc
    plugins --> doc
    plugins --> sel
```

Cách đọc:

- Mũi tên `A --> B` nghĩa là A phụ thuộc B. Sơ đồ chỉ vẽ các cạnh chính, không vẽ mọi phụ thuộc vào `java-lib`, `java-jackson`, `java-csv`.
- Mọi submodule của `java-infra` kế thừa `java-lib` (từ `java-core`) qua pom cha.
- `app` của Dev Desk không phụ thuộc trực tiếp vào plugin: plugin được nạp lúc runtime từ zip, xem [../subsystems/dev-desk.md](../subsystems/dev-desk.md).
- Mỗi `plugin-*` chỉ phụ thuộc `tool-dev-desk-api` và core tool của nó. Bảng đầy đủ plugin ở [README Dev Desk](../../modules/tool-dev-desk/README.md#plugins).

## Ứng dụng

| Ứng dụng | Cách chạy | Dùng core nào |
| --- | --- | --- |
| Dev Desk (`tool-dev-desk-app`) | Web UI, plugin nạp lúc runtime | Mọi core tool qua plugin |

Một số core và workflow cũng chạy độc lập như CLI: `tool-doc-trans-tcm-core`, `tool-citation-check-core`, `tool-todo-core`, `tool-finance-sync-core`, `tool-price-compare-core`. Lệnh chạy: [tools/README.md](../../tools/README.md).

## Luồng LLM xuyên suốt

Hầu hết tool gọi LLM đều đi qua `java-ai`: cấu hình provider đọc từ môi trường (`LlmEnvConfig`), `LlmProvider` chọn factory, factory dựng `ChatModel`, `SpringAiLlmClient` bọc lại. Chi tiết: [../subsystems/java-ai.md](../subsystems/java-ai.md). `java-claude-code` là đường riêng cho Claude qua Anthropic Java SDK (prompt caching, token counting), đồng thời giữ phần gọi tiến trình Claude Code CLI mà `java-ai` bọc lại, gồm cả việc chạy skill (package `tungnn.tutor.java.ai.skill`).
