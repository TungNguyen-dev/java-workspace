# Plan: So sánh giá sản phẩm theo tên (tool-price-compare-core)

> Trạng thái: Active · Cập nhật: 2026-12-18 · Module: `modules/tool/tool-core/tool-price-compare-core`

## Context

Cần một tool nhận tên sản phẩm, để AI chuẩn hoá tên, tự tìm link bán hàng trên mạng, crawl giá ở nhiều nơi rồi tính giá cuối thực trả (khuyến mãi trên trang cộng voucher, thẻ ngân hàng do user khai báo). Có hai cách chạy: CLI jar và plugin Dev Desk.

## Hướng làm

Module mới `tool-price-compare-core` dùng `tool-crawler-core` (Selenium pool, `DefaultWebCrawlService`) và `java-ai` (`LlmClient.entity(system, user, Class)`). Pipeline: tên → `ProductQuery` → trang search từng shop → link ứng viên → `OfferMatcher` → crawl trang sản phẩm → `Offer` → `PriceCalculator` → báo cáo Markdown/CSV. Mô tả đầy đủ ở [README module](../../modules/tool/tool-core/tool-price-compare-core/README.md).

Quyết định chính:

- Không sửa `tool-crawler-core`. `AbstractWebCrawler` chuyển HTML sang Markdown nên mất JSON-LD và meta giá; module mới có `PriceWebCrawler` riêng giữ chúng lại và liệt kê link tuyệt đối (Markdown cũng bỏ link tương đối).
- Giá trong JSON-LD thắng giá LLM trả về. Mọi số và URL do LLM trả về phải xuất hiện trong text đã crawl (`PriceGuard`).
- `PriceCalculator` thuần deterministic, không dùng LLM.
- Shopee và Lazada có `antiBot`: concurrency 1, bắt buộc trình duyệt có cửa sổ và có bước chờ đăng nhập. Nguồn generic dùng DuckDuckGo HTML, best effort.

## Các bước

1. Phase 1: core, calculator, extractor, matcher, search, service, report, CLI. Xong.
2. Phase 2: Shopee, Lazada và nguồn generic. Đã có trong cấu hình mặc định, registry và CLI; chưa chạy thử trên trang thật.
3. Phase 3: `plugin-price-compare`. Xong.
4. Phase 4: áp quy tắc của skill `product-price-lookup`. Xong phần code và test: chỉ trừ khuyến mãi giảm thẳng giá (ưu đãi thẻ/ví trên trang, quà, trả góp chỉ ghi chú), khuyến mãi cùng trang chỉ cộng dồn khi trang nói rõ, flash sale dùng giá thường, voucher người dùng đánh dấu chưa xác minh kèm giá không voucher; tách biến thể (Pro/Plus/Max/..., `S24+`) sang bảng tham khảo; tìm lại bằng alias khi shop không ra kết quả; link không lấy được giá thành dòng "See the page"; report có cột cách tính, cờ sàn bên thứ ba, tóm tắt; thêm Điện Máy Xanh, Hoàng Hà Mobile, Di Động Việt (Phong Vũ render bằng JS nên chỉ là ví dụ cấu hình).
5. Phase 5: report là một bảng phẳng kiểu CSV, mỗi dòng một sản phẩm × một nguồn (sản phẩm và biến thể, giá, nguồn tham khảo gồm `url`, `foundVia`, `crawledAt`, khuyến mãi và ghi chú), dùng chung `ReportRow` cho `report.md` và `report.csv`; CSV ghi UTF-8 có BOM cho Excel. Phần tóm tắt từng sản phẩm của Phase 4 và bảng "Other variants" riêng đã bỏ. Xong code và test.

## Verification

- `mvn -pl modules/tool/tool-core/tool-price-compare-core test` (80 test) và `mvn -pl modules/tool/tool-dev-desk/tool-dev-desk-plugins/plugin-price-compare test` (6 test), không cần mạng hay key.
- Còn lại: chạy tay với một link thật, ví dụ `tools/run-jar.sh tool-price-compare-core-<version>-all "iPhone 16 Pro 256GB" --model <spec> --sources tiki,tgdd`, đối chiếu giá cuối với trang; sau đó chạy Shopee/Lazada không headless và nạp zip plugin vào Dev Desk.

## Kết quả

Phase 1, 3, 4 và 5 đã có code và test pass. Chưa kiểm chứng với trang thật: URL search mặc định của từng shop (có thể đổi theo thời gian), selector không dùng nên không bị ảnh hưởng, nhưng nội dung trang tìm kiếm của Shopee/Lazada có thể bị chặn. Chưa kiểm chứng: URL search của Điện Máy Xanh, Hoàng Hà, Di Động Việt mới kiểm bằng curl (trang trả về link sản phẩm), chưa qua Selenium.
