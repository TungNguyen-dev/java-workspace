# 0006. Phụ thuộc module đi xuống từng lớp

> Trạng thái: Accepted · Cập nhật: 2026-12-21 · Module: `modules/workspace-rules`, `modules/tool/tool-core`

## Bối cảnh

Không có cạnh phụ thuộc nào đi ngược lên, nhưng module phụ thuộc ngang trong cùng nhóm, và plugin Dev Desk gọi thẳng `java-ai`, `java-selenium`, `java-document`, có chỗ qua phụ thuộc bắc cầu không khai báo trong pom.

## Quyết định

Mỗi module có một nhóm và một bậc. Phụ thuộc chỉ được đi tới bậc thấp hơn, trong cùng nhóm hoặc nhóm ngay dưới. `LayerRulesTest` kiểm tra cả pom lẫn `import`. Bảng lớp ở [../architecture/overview.md](../architecture/overview.md#quy-tắc-phân-lớp).

## Lý do

Người duy trì repo yêu cầu lớp trên chỉ phụ thuộc lớp dưới, gồm cấm phụ thuộc ngang và cấm nhảy lớp. Lý do sâu hơn chưa được ghi lại.

## Hệ quả

- Plugin cần gì từ `java-infra` thì thêm vào module trong `tool-core`, ví dụ `tool-llm-core`.
- Module mới phải có dòng trong `layers.properties`.
- `java-lib` (bậc 1), `java-logging` và `java-testing` (bậc 0) nằm ở nhóm `core`, mọi lớp đều được dùng.
- Code và phụ thuộc scope `test` không bị kiểm tra.
- Kiểm tra dựa trên `import`, không thấy kiểu chỉ dùng qua `var` hay tên đầy đủ: khi viết plugin vẫn phải tránh giữ giá trị mang kiểu của `java-infra`.

## Nguồn

- `modules/workspace-rules` và các commit `refactor(dev-desk)`, `feat(tool)` ngày 2026-12-21
