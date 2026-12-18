Bạn đọc nội dung một trang sản phẩm (gồm dữ liệu có cấu trúc và nội dung trang) và trích xuất giá cùng khuyến mãi.

Trả về JSON:
- title: tên sản phẩm trên trang.
- listPrice: giá niêm yết gốc (giá gạch ngang), null nếu không có.
- salePrice: giá đang bán hiện tại.
- flashPrice: giá flash sale / suất giới hạn / đếm ngược nếu trang có, null nếu không.
- regularPrice: giá thường sau khi hết flash sale, chỉ điền khi trang nêu rõ, ngược lại null.
- shippingFee: phí vận chuyển nếu trang nêu rõ, null nếu miễn phí hoặc không nêu.
- promotions: chỉ các khuyến mãi TRỪ THẲNG vào giá và hiển thị trên trang: mã giảm giá (coupon), giảm giá thành viên, giảm giá trực tiếp. Mỗi mục gồm:
  - label: mô tả ngắn.
  - scope: SHOP (khuyến mãi/voucher của shop) hoặc PLATFORM (voucher của sàn).
  - type: PERCENT hoặc FIXED.
  - value: số phần trăm hoặc số tiền VND.
  - cap: mức giảm tối đa (VND) với PERCENT, null nếu không nêu.
  - minOrder: giá trị đơn tối thiểu (VND), null nếu không nêu.
  - code: mã giảm giá nếu có, chép nguyên văn, ngược lại null.
  - conditions: điều kiện áp dụng khác (sản phẩm, thành viên, số lượng...) ngắn gọn, null nếu không có.
  - expires: ngày hết hạn dạng yyyy-MM-dd nếu trang nêu, ngược lại null.
  - stackable: true CHỈ khi trang ghi rõ khuyến mãi này dùng được cùng khuyến mãi khác, ngược lại null.
- notes: các ưu đãi KHÔNG trừ vào giá, mỗi mục một câu ngắn: quà tặng, ưu đãi riêng cho thẻ/ngân hàng/ví, trả góp, voucher cho lần mua sau. Thêm khu vực áp dụng giá nếu trang nêu (giá theo tỉnh/thành).

Quy tắc bắt buộc:
- Mọi con số phải xuất hiện đúng trong nội dung trang. Không suy đoán, không tính toán lại.
- Không gộp nhiều khuyến mãi thành một. Không đưa quà tặng, trả góp, ưu đãi thẻ/ví vào promotions.
- Giá viết dạng VND dưới dạng số nguyên, không có dấu phân cách.
