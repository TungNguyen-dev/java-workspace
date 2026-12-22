# SDLC: Benchmark

> Trạng thái: Active · Cập nhật: 2026-12-09 · Module: `modules/benchmark/java-benchmark`

## Phạm vi

`java-benchmark` chứa các benchmark JMH (root package `tungnn.tutor.java.benchmark`), hiện có `JMH_01_HelloWorld`. Đo code của workspace: muốn đo module nào thì thêm nó làm dependency trong pom (được dùng `tool`, `composite`, `component`, `base`). Không là phụ thuộc của module nào khác.

## Các pha

Phần chung: [README SDLC](README.md). Loại này không có release và không có vận hành.

| Pha | Khác biệt của loại này |
| --- | --- |
| Yêu cầu | Nêu câu hỏi hiệu năng cần trả lời (so sánh A với B, hay đo một thao tác), không đo vô định |
| Thiết kế | Chọn chế độ đo (throughput hay average time), đơn vị, và cách tránh dead-code elimination (trả giá trị hoặc dùng `Blackhole`) |
| Code | Class `JMH_<NN>_<Tên>` có `@Benchmark` và `main` riêng để chạy từ IDE. `jmh-generator-annprocess` ở scope `provided` sinh mã benchmark lúc compile |
| Test | Benchmark không phải test và không chạy trong `mvn test`. Kiểm tra rằng nó chạy xong và kết quả có nghĩa: warmup đủ, có fork, hai lần chạy cho số cùng cỡ |
| Build/đóng gói | `mvn -pl modules/benchmark/java-benchmark -am clean package -DskipTests` tạo shaded jar `benchmarks.jar` (profile `dev` mặc định, `mainClass` là `org.openjdk.jmh.Main`) |
| Release/triển khai | Không có. Chạy bằng `java -jar` trên jar vừa build hoặc từ IDE |
| Vận hành/bảo trì | Kết quả phụ thuộc máy, JDK và tải nền; khi ghi số vào docs hay plan thì ghi kèm JDK và máy. Nâng JDK hoặc `jmh.version` thì chạy lại benchmark liên quan |
| Ngừng dùng | Xóa class benchmark; xóa module nếu hết benchmark, gỡ khỏi pom gốc và README gốc |

## Definition of Done riêng

- [ ] Benchmark có warmup, measurement và fork khai báo tường minh.
- [ ] Kết quả không bị JIT loại bỏ (đã dùng giá trị trả về hoặc `Blackhole`).
- [ ] Chạy được từ IDE và từ `benchmarks.jar`.
- [ ] Bảng class trong [README java-benchmark](../../modules/benchmark/java-benchmark/README.md) có dòng cho class mới.

## Xem thêm

- [README java-benchmark](../../modules/benchmark/java-benchmark/README.md)
