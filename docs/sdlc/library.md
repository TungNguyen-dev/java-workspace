# SDLC: Thư viện

> Trạng thái: Active · Cập nhật: 2026-12-31 · Module: `modules/java/java-core`, `modules/java/java-sample`, `modules/java/java-base`, `modules/java/java-infra`

## Phạm vi

Jar dùng làm phụ thuộc cho module khác, không tự chạy. Gồm mẫu ngôn ngữ và tiện ích (`java-core/*`, chỉ để demo), mẫu chạy được của thư viện (`java-sample/*`, chỉ để học, không module nào phụ thuộc), nền tảng dùng chung (`java-base/*`: `java-foundation`, `java-logging`, `java-testing`), và wrapper quanh thư viện hoặc dịch vụ bên thứ ba (`java-infra/java-component/*` bọc một thư viện, ví dụ `java-selenium`, `java-document`; `java-infra/java-composite/*` ghép nhiều component, ví dụ `java-ai`).

## Các pha

Phần chung: [README SDLC](README.md).

| Pha | Khác biệt của loại này |
| --- | --- |
| Yêu cầu | Mỗi module trong `java-component` bọc đúng một thư viện, một mối quan tâm. Cần bọc thư viện mới thì tạo component mới, không nhét vào module có sẵn. Module ghép nhiều component thì đặt ở `java-composite` |
| Thiết kế | Đặt tên `java-<tên>`, package `tungnn.tutor.java.<khu vực>`. Chọn giữa các hướng tích hợp (như bỏ auto-configuration của Spring AI) thì ghi ADR, ví dụ [ADR 0001](../decisions/0001-no-spring-ai-auto-configuration.md) |
| Code | Submodule `java-infra` kế thừa `java-foundation` qua pom cha. Version Spring AI và Jackson khai báo một lần ở `modules/java/java-infra/pom.xml`, không lặp trong submodule. Module nền (`java-logging`, `java-testing`) kế thừa `java-base-starter`, không kế thừa root, xem [ADR 0003](../decisions/0003-logging-resource-only.md) và [ADR 0005](../decisions/0005-shared-testing-module.md) |
| Test | `*Test` chạy không cần mạng: dùng `StubServer` và `FixtureUtils` từ `java-testing`, hoặc `ChatModel` giả. Phần cần dịch vụ thật viết thành `*LiveIT` có `@EnabledIfEnvironmentVariable`. Chi tiết: [../guides/testing.md](../guides/testing.md) |
| Build/đóng gói | `mvn -pl modules/java/java-infra/<java-component|java-composite>/<module> -am clean install -DskipTests`. Không shade, artifact là jar thường |
| Release/triển khai | Không có registry. Phát hành là `mvn install` vào repo Maven cục bộ để module khác phụ thuộc vào được |
| Vận hành/bảo trì | Nâng version thư viện bên thứ ba ở pom khai báo nó; Spring AI và Jackson có thêm bản riêng ở `modules/tool/tool-dev-desk/pom.xml`, phải sửa cả hai ([conventions](../guides/conventions.md#module-và-phụ-thuộc)). Biến cấu hình thuộc về module sở hữu, xem [../guides/configuration.md](../guides/configuration.md) |
| Ngừng dùng | Gỡ `<module>` khỏi pom cha, gỡ phụ thuộc ở module dùng nó, cập nhật [../architecture/overview.md](../architecture/overview.md) và bảng module trong README cha |

## Definition of Done riêng

- [ ] README module có mục đích, bảng class và mục Configuration nếu đọc biến môi trường.
- [ ] Mọi test cần key là `*LiveIT` với điều kiện môi trường; điều kiện đã thêm vào bảng ở [../guides/testing.md](../guides/testing.md).
- [ ] Không khai báo lại JUnit, AssertJ, Mockito hay `junit-platform.properties` trong pom con (đã có từ `java-testing`).
- [ ] Phụ thuộc mới giữa module đã vẽ vào sơ đồ ở overview.

## Xem thêm

- [../subsystems/java-ai.md](../subsystems/java-ai.md) và [../guides/add-llm-provider.md](../guides/add-llm-provider.md): ví dụ mở rộng một thư viện
- [README java-infra](../../modules/java/java-infra/README.md), [README java-core](../../modules/java/java-core/README.md), [README java-sample](../../modules/java/java-sample/README.md)
