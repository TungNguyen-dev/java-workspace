# 0006. Phụ thuộc module đi xuống từng lớp

> Trạng thái: Accepted · Cập nhật: 2026-12-22 · Module: `modules/workspace-rules`, `modules/tool/tool-core`

## Bối cảnh

Không có cạnh phụ thuộc nào đi ngược lên, nhưng module phụ thuộc ngang trong cùng nhóm, và plugin Dev Desk gọi thẳng `java-ai`, `java-selenium`, `java-document`, có chỗ qua phụ thuộc bắc cầu không khai báo trong pom.

## Quyết định

Mỗi module có một nhóm và một bậc. Phụ thuộc chỉ được đi tới bậc thấp hơn, trong cùng nhóm hoặc nhóm ngay dưới. `LayerRulesTest` kiểm tra cả pom lẫn `import`. Bảng lớp ở [../architecture/overview.md](../architecture/overview.md#quy-tắc-phân-lớp).

## Lý do

Người duy trì repo yêu cầu lớp trên chỉ phụ thuộc lớp dưới, gồm cấm phụ thuộc ngang và cấm nhảy lớp. Lý do sâu hơn chưa được ghi lại.

## Hệ quả

- Plugin cần gì từ `java-infra` thì thêm vào module trong `tool-core`, ví dụ `tool-llm-core`.
- Module mới phải có dòng trong `layers.properties` và nằm đúng thư mục của nhóm nó: `modules/java/java-base`, `modules/java/java-infra/java-component`, `modules/java/java-infra/java-composite`, `modules/tool` hoặc `modules/spring`.
- Module trong `spring` chỉ được dùng `composite`, `component` và `base`, không dùng `tool`.
- `java-foundation` (bậc 1), `java-logging` và `java-testing` (bậc 0) nằm ở nhóm `base`, mọi lớp đều được dùng.
- `java-benchmark` ở nhóm `benchmark` (bậc 8, thư mục `modules/benchmark/java-benchmark`) được dùng `tool`, `composite`, `component` và `base` để đo code của workspace, không là phụ thuộc của ai.
- `java-infra` tách hai nhóm: `component` (bọc một thư viện, chỉ dùng `base`) và `composite` (ghép component). `java-core` chỉ còn mẫu để học, không là phụ thuộc của ai, nên các mẫu dùng chung đã chuyển khỏi `java-lib` sang `java-sample`.
- Code và phụ thuộc scope `test` không bị kiểm tra.
- Kiểm tra dựa trên `import`, không thấy kiểu chỉ dùng qua `var` hay tên đầy đủ: khi viết plugin vẫn phải tránh giữ giá trị mang kiểu của `java-infra`.

## Nguồn

- `modules/workspace-rules` và các commit `refactor(dev-desk)`, `feat(tool)` ngày 2026-12-21
