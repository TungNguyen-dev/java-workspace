# 0002. Hội thoại nhiều lượt dùng Session Memory

> Trạng thái: Accepted · Cập nhật: 2026-12-19 · Module: `modules/java/java-infra/java-composite/java-ai`

## Bối cảnh

Cần hội thoại nhiều lượt cho `TextChat`. Spring AI 2.1 có hai cơ chế: `ChatMemory` và Session Memory.

## Quyết định

Dùng Spring AI Session Memory (`SessionChat`, `SessionUtils`). Không dùng `ChatMemory`.

## Lý do

README `java-ai` ghi: "`ChatMemory` is deprecated in Spring AI 2.1 and is not used here". Lý do là deprecation, nên không xây mới trên API sắp bị bỏ.

## Hệ quả

- Bảng ánh xạ `ChatMemory` sang Session Memory nằm trong README `java-ai`.
- System prompt gửi kèm mỗi lượt và không được lưu trong session.
- Nén lịch sử qua `SessionUtils.windowAdvisors` hoặc `SessionUtils.summarizingAdvisors`.

## Nguồn

- `modules/java/java-infra/java-composite/java-ai/README.md`, mục Session memory
- commit `cd02d22` (feat(ai): add Spring AI session memory support to java-ai)
