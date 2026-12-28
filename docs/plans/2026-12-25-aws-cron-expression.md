# Plan: Cron AWS cho `java-cron-expression`

> Trạng thái: Done · Cập nhật: 2026-12-29 · Module: `modules/java/java-infra/java-component/java-cron-expression`

## Context

`CronUtils` chỉ làm việc với các dialect của `CronType` (UNIX, QUARTZ, SPRING…). `cron-utils` 9.2.1 không có dialect AWS, nên chưa parse, mô tả hay tính được lịch cho biểu thức `cron(...)` của EventBridge Scheduler và EventBridge rules.

AWS cron có 6 field (minutes, hours, day-of-month, month, day-of-week, year), không có second; day-of-week 1 = SUN; một trong day-of-month và day-of-week phải là `?`. Không làm `rate()` và `at()`.

## Hướng làm

Thêm class `AwsCronUtils` với `CronDefinition` tự dựng bằng `CronDefinitionBuilder.defineCron()`. `CronUtils` giữ nguyên API public, chỉ tách lõi package-private nhận `CronDefinition` để dùng chung.

Đã thử trên jar thật: định nghĩa này parse đúng 9/10 ví dụ của AWS. Ví dụ còn lại (`20-2`) cần chuẩn hoá trước khi parse.

| File (trong module) | Thay đổi |
| --- | --- |
| `src/main/java/.../cron/AwsCronUtils.java` | Mới |
| `src/main/java/.../cron/CronUtils.java` | Tách lõi nhận `CronDefinition`; message và hành vi không đổi |
| `src/test/java/.../cron/AwsCronUtilsTest.java` | Mới |
| `src/test/java/.../cron/CronUtilsTest.java` | Thêm test hồi quy cho generate với UNIX |
| `README.md` | Mục AWS: cú pháp, ví dụ, giới hạn |

Không thêm dependency.

`AwsCronUtils` gồm:

- `definition()`, `parseAndValidate`, `isValid`, `describe`.
- `getNextExecution`, `getLastExecution`, `getTimeToNextExecution`, `getTimeFromLastExecution`.
- `generateCronForDateRanges`, `generateCronForDayOfMonths`.
- `toAwsExpression` (bọc `cron(...)`), `toQuartz`, `fromQuartz`, `toUnix`, `fromUnix`.

Quyết định mặc định:

- Nhận cả dạng `cron(...)` và dạng trần.
- Range vòng chỉ hỗ trợ ở minute và hour (`20-2` thành `20-23,0-2`); range vòng có bước hoặc ở month, day-of-week thì báo lỗi.
- Chặn nhiều `#` (thư viện cho qua, AWS không).
- Mapping không được bỏ dữ liệu âm thầm: second khác `0` hoặc year khác `*` mà đích không có thì báo lỗi.
- DST không chỉnh, chỉ ghi trong README.

## Các bước

### Phase 1: Thêm dialect AWS

Một agent `slot-coder`, slot `java-workspace-2`, branch `feat/aws-cron-expression`, PR vào `master`.

1. Tách lõi trong `CronUtils`. Điều kiện đặt `?` cho day-of-week giữ nguyên với `CronType`; definition custom thì xét field có hỗ trợ `?`.
2. Viết `AwsCronUtils`: định nghĩa, chuẩn hoá đầu vào, các method ở trên.
3. Viết test (bên dưới) và cập nhật README.
4. Commit `feat(cron): add AWS EventBridge cron support`, mở PR, merge khi test pass.

> **Comment (2026-12-29, from Phase 1):** `toQuartz` không dùng `CronMapper` mà ghép `0 ` vào biểu thức đã chuẩn hoá rồi parse lại bằng QUARTZ, vì hai dialect cùng cú pháp và cùng cách đánh số day-of-week. Nhờ vậy `#` map được sang QUARTZ, khác với ghi nhận ở mục Rủi ro. Chiều `fromQuartz` cũng làm tương tự.

> **Comment (2026-12-29, from Phase 1):** `cron-utils` đổi nghĩa khi map step day-of-week sang UNIX (`2/2` thành `1/2`, tính thêm Chủ nhật). `toUnix` viết lại thành dạng có điểm cuối (`1-6/2`). `fromUnix` báo lỗi với step không có điểm cuối (`1/2`) và range kết thúc bằng `7` (`0-7` bị map thành riêng Chủ nhật).

> **Comment (2026-12-29, from Phase 1):** `toUnix` có thể trả step dạng `0/15` ở minute, hour, day-of-month: `cron-utils` hiểu được, một số `crontab` thật không nhận. Chưa xử lý.

> **Comment (2026-12-29, from Phase 1):** `describe` còn sai với step day-of-week (`*/2` thành "every Monday days"), ngoài `L` và `#` đã biết. Đã ghi vào README module.

> **Comment (2026-12-29, from Phase 1):** Chưa xác minh trên AWS thật: range vòng đi kèm day-of-week (bảng ví dụ của AWS nói `20-2` `MON-FRI` chạy 00:00-02:00 sáng thứ Hai, khớp cách tính theo ngày lịch, nhưng không rõ sáng thứ Bảy); `L-3`, `MONL` và `L` trong danh sách được thư viện nhận nhưng tài liệu AWS không nêu.

## Rủi ro

- Range vòng đi kèm day-of-week (`20-2 ? * MON-FRI`): bản chuẩn hoá tính theo ngày lịch, nên 00:00 thứ Bảy không chạy. Chưa xác minh được AWS xử lý thế nào.
- DST, giờ lặp: thư viện chạy ở lần đầu, AWS Scheduler chạy ở lần thứ hai.
- Lỗi của `cron-utils`: `describe` sai với `L` và nhiều `#`; không map được `#` sang QUARTZ và `L` sang UNIX.
- `generateCronFor*` bỏ day-of-week gốc (ví dụ `MON-FRI`), giống hành vi hiện có với QUARTZ.

## Verification

```bash
mvn fmt:format
mvn -pl modules/java/java-infra/java-component/java-cron-expression -am test
mvn -B -ntp verify
```

Test cần có:

- 10 ví dụ của AWS, cả hai dạng đầu vào.
- Biểu thức sai: cả hai field ngày có giá trị, 5 hoặc 7 field, giá trị ngoài khoảng, year 1969 và 2200, nhiều `#`, range vòng không hỗ trợ.
- Next execution cho `1` (Chủ nhật), `6L`, `L`, `15W`, `22-2`, `20-2` kèm `MON-FRI`.
- Generate và mapping hai chiều với QUARTZ, UNIX, kể cả các trường hợp phải báo lỗi.

## Kết quả

Phase 1 đã xong:

- `AwsCronUtils` mới; `CronUtils` tách lõi package-private nhận `CronDefinition`, API public không đổi.
- README và `package-info.java` của module đã cập nhật.
- `mvn -pl modules/java/java-infra/java-component/java-cron-expression -am test` và `mvn -B -ntp verify` pass.
- DST đã thử với `America/New_York`: giờ bị nhảy thì bỏ qua, giờ lặp thì chạy ở lần đầu, đúng như mục Rủi ro.
