# Kiến trúc tổng quan

> Trạng thái: Active · Cập nhật: 2026-12-31 · Module: toàn workspace

Workspace là một multi-module Maven (`java-workspace`, JDK 25). Package root của code là `tungnn.tutor.java.*`. Sơ đồ dưới đây dựng từ các `<artifactId>` nội bộ trong `pom.xml` của từng module; khi thêm hoặc đổi phụ thuộc module, cập nhật sơ đồ này.

## Quy tắc phân lớp

Mỗi module thuộc một nhóm và một bậc. Phụ thuộc `A --> B` hợp lệ khi bậc của B thấp hơn bậc của A, và B cùng nhóm với A hoặc ở nhóm ngay dưới. Nhóm ngay dưới: `app` → `tool` → `composite` → `component` (`tool` dùng được cả `composite` lẫn `component`), và `spring` → `composite`/`component` (`tool` và `spring` không dùng lẫn nhau). Nhóm `base` là nền, mọi nhóm đều được dùng; `java-core` (demo) thuộc nhóm `standalone`, không là phụ thuộc của module nào; `java-benchmark` thuộc nhóm `benchmark` ở bậc cao nhất, được dùng `tool`, `composite`, `component` để đo code của workspace (không dùng `app`, `spring`) và cũng không là phụ thuộc của ai; `java-sample` (mẫu dùng thư viện) thuộc nhóm `sample` ở bậc 8, được dùng `composite`, `component`, `base` và cũng không là phụ thuộc của ai; code và phụ thuộc scope `test` không bị kiểm tra.

| Nhóm | Bậc | Module |
| --- | --- | --- |
| app | 11 | `tool-dev-desk-app` |
| app | 10 | `tool-dev-desk-mcp` |
| app | 9 | `tool-dev-desk-core`, `plugin-*` |
| app | 8 | `tool-dev-desk-api` |
| tool | 7 | `tool-doc-trans-tcm-core`, `tool-price-compare-core` |
| tool | 6 | Các module còn lại của `tool-core` |
| tool | 5 | `tool-llm-core` |
| spring | 5 | Các module demo trong `spring-core`, `spring-boot`, `spring-projects`; `spring-ai-agent` |
| composite | 4 | `java-embedding` |
| composite | 3 | `java-ai`, `java-obsidian`, `java-aws` |
| component | 2 | Các module của `java-component` |
| base | 1 | `java-foundation` |
| base | 0 | `java-logging`, `java-testing` |
| benchmark | 8 | `java-benchmark` |
| sample | 8 | Các module của `java-sample` |
| standalone | 0 | Các module của `java-core` |

`java-base-starter` (pom cha của root, `java-logging`, `java-testing`) chỉ giữ cấu hình build, không phải phụ thuộc nên không có bậc.

## Cây thư mục

Thư mục phản ánh lớp: `LayerRulesTest` kiểm tra mỗi module nằm đúng thư mục của nhóm nó.

```text
modules/
├── java/               base, component, composite, sample, mẫu đứng riêng
│   ├── java-core/      demo, JLS (standalone)
│   ├── java-sample/    mẫu dùng thư viện (sample)
│   ├── java-base/      java-base-starter, java-logging, java-testing, java-foundation
│   └── java-infra/
│       ├── java-component/   wrapper một thư viện
│       └── java-composite/   ghép nhiều component
├── tool/               tool, app
│   ├── tool-core/
│   └── tool-dev-desk/
├── benchmark/          benchmark
│   └── java-benchmark/
├── spring/             spring
│   ├── spring-core/
│   ├── spring-boot/
│   ├── spring-projects/
│   └── spring-ai-agent/  đứng riêng (Spring AI Agent, thử nghiệm)
└── workspace-rules/    kiểm tra quy tắc phân lớp
```

Các mẫu trong `java-core` đứng riêng: chỉ được dùng module của nhóm `base` và không là phụ thuộc của module nào khác. Mẫu của một thư viện nằm ở `java-sample`, mỗi thư viện một module: mẫu của `java-<tên>` ở `java-sample-<tên>` (quy ước ở [README java-sample](../../modules/java/java-sample/README.md)). `java-benchmark` (JMH) nằm ở `modules/benchmark`, ngoài cây `java/`, vì nó đo code của các lớp khác.

`modules/workspace-rules` kiểm tra quy tắc này bằng `LayerRulesTest`, xem [README](../../modules/workspace-rules/README.md) và [ADR 0006](../decisions/0006-module-layers.md).

## Vai trò các nhóm

| Nhóm | Vai trò |
| --- | --- |
| `base` | `java-foundation`: tiện ích dùng chung, không phụ thuộc thư viện ngoài ở main scope. `java-logging`: backend Log4j2 dùng chung, [ADR 0003](../decisions/0003-logging-resource-only.md). `java-testing`: test dependencies và helper, [ADR 0005](../decisions/0005-shared-testing-module.md). |
| `java-core` | Mẫu ngôn ngữ, JLS, design pattern, thuật toán: chỉ để học, không là phụ thuộc |
| `java-sample` | Mẫu chạy được của thư viện trong workspace và SDK bên ngoài: chỉ để học, không là phụ thuộc |
| `component`, `composite` | `java-component`: wrapper quanh một thư viện/dịch vụ bên thứ ba, chỉ dùng `base`. `java-composite`: ghép nhiều component (`java-ai`, `java-aws`, `java-obsidian`, `java-embedding`) |
| `tool-core` | Logic của từng tool và các facade cho ứng dụng (`tool-llm-core`, `tool-document-converter-core`). Một số chạy được như jar (`-all` shaded jar) |
| `tool-dev-desk` | Ứng dụng Spring Boot lưu trữ các core tool qua plugin |
| Ngoài cây Maven | `tools/`, `storage/`, `docs/`: script, dữ liệu cục bộ, tài liệu |

## Sơ đồ phụ thuộc

```mermaid
flowchart TD
    subgraph app[tool-dev-desk]
        dapp[tool-dev-desk-app]
        dmcp[tool-dev-desk-mcp]
        dcore[tool-dev-desk-core]
        plugins[plugin-*]
        api[tool-dev-desk-api]
    end

    subgraph wf[tool, bậc 7]
        med[tool-doc-trans-tcm-core]
        pc[tool-price-compare-core]
    end

    subgraph core[tool, bậc 6]
        dt[tool-doc-trans-core]
        tc[tool-text-correction-core]
        cit[tool-citation-check-core]
        cr[tool-crawler-core]
        fin[tool-finance-sync-core]
        usage[tool-ai-usage-core]
        hist[tool-ai-history-core]
        conv[tool-document-converter-core]
        dbs[tool-db-schema-core]
        sub[tool-subtitle-core]
    end

    llm[tool-llm-core]

    subgraph composite[java-composite]
        embed[java-embedding]
        ai[java-ai]
        obs[java-obsidian]
        aws[java-aws]
    end

    subgraph component[java-component]
        claude[java-claude]
        doc[java-document]
        sel[java-selenium]
        jackson[java-jackson]
        csv[java-csv]
        mail[java-mail]
        ini[java-ini]
        pipe[java-pipeline]
        cron[java-cron]
    end

    bench[java-benchmark]

    fimport[spring-file-import]

    dapp --> dcore
    dapp --> api
    dapp --> dmcp
    dmcp --> dcore
    dmcp --> api
    dcore --> api
    plugins --> api
    plugins --> med
    plugins --> pc
    plugins --> dt
    plugins --> tc
    plugins --> cit
    plugins --> cr
    plugins --> usage
    plugins --> conv
    plugins --> sub
    plugins --> llm

    med --> dt
    med --> tc
    med --> llm
    pc --> cr
    pc --> llm
    dt --> llm
    tc --> llm
    llm --> ai

    med --> ai
    med --> pipe
    med --> doc
    med --> csv
    med --> jackson
    pc --> ai
    pc --> sel
    pc --> doc
    pc --> csv
    pc --> jackson
    dt --> ai
    dt --> doc
    dt --> csv
    dt --> jackson
    tc --> ai
    tc --> doc
    cit --> doc
    cr --> ai
    cr --> sel
    cr --> obs
    cr --> doc
    fin --> ai
    fin --> mail
    fin --> sel
    fin --> doc
    fin --> csv
    fin --> jackson
    usage --> ai
    hist --> ai
    hist --> jackson
    conv --> doc
    sub --> llm
    sub --> ai
    sub --> jackson

    embed --> ai
    embed --> doc
    ai --> claude
    obs --> jackson
    aws --> ini

    bench --> cron

    fimport --> csv
```

Cách đọc:

- Mũi tên `A --> B` nghĩa là A phụ thuộc B. Sơ đồ không vẽ `java-foundation`, `java-logging`, `java-testing`.
- Mọi submodule của `java-infra` kế thừa `java-foundation` qua pom cha.
- `app` của Dev Desk không phụ thuộc trực tiếp vào plugin: plugin được nạp lúc runtime từ zip, xem [../subsystems/dev-desk.md](../subsystems/dev-desk.md).
- Plugin chỉ phụ thuộc `tool-dev-desk-api` và module của `tool-core`. Bảng đầy đủ plugin ở [README Dev Desk](../../modules/tool/tool-dev-desk/README.md#plugins).

## Ứng dụng

| Ứng dụng | Cách chạy | Dùng core nào |
| --- | --- | --- |
| Dev Desk (`tool-dev-desk-app`) | Web UI, plugin nạp lúc runtime | Mọi core tool qua plugin |

Một số core và workflow cũng chạy độc lập như CLI: `tool-doc-trans-tcm-core`, `tool-citation-check-core`, `tool-todo-core`, `tool-finance-sync-core`, `tool-price-compare-core`, `tool-db-schema-core`, `tool-subtitle-core`. Lệnh chạy: [tools/README.md](../../tools/README.md).

## Luồng LLM xuyên suốt

Hầu hết tool gọi LLM đều đi qua `java-ai`: cấu hình provider đọc từ môi trường (`LlmEnvConfig`), `LlmProvider` chọn factory, factory dựng `ChatModel`, `SpringAiLlmClient` bọc lại. Chi tiết: [../subsystems/java-ai.md](../subsystems/java-ai.md). `java-claude` chỉ giữ phần gọi tiến trình Claude Code CLI (đọc cấu hình `CLAUDE_CLI_*`, cộng cost và token giữa các lượt) mà `java-ai` bọc lại, gồm cả việc chạy skill (package `tungnn.tutor.java.ai.skill`); gọi API thì đi qua `java-ai`. Module trong `tool-core` không phụ thuộc trực tiếp vào `java-claude` (`LayerRulesTest`).
