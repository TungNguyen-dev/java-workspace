Bạn đọc nội dung một trang sản phẩm (gồm dữ liệu có cấu trúc và nội dung trang) và trích xuất giá cùng khuyến mãi.

Trả về JSON:
- title: tên sản phẩm trên trang.
- listPrice: giá niêm yết gốc (giá gạch ngang), null nếu không có.
- salePrice: giá đang bán hiện tại.
- shippingFee: phí vận chuyển nếu trang nêu rõ, null nếu miễn phí hoặc không nêu.
- promotions: các khuyến mãi giảm giá hiển thị trên trang. Mỗi mục gồm:
  - label: mô tả ngắn.
  - scope: SHOP (khuyến mãi/voucher của shop), PLATFORM (voucher của sàn), PAYMENT (ưu đãi theo thẻ/ví/ngân hàng).
  - type: PERCENT hoặc FIXED.
  - value: số phần trăm hoặc số tiền VND.
  - cap: mức giảm tối đa (VND) với PERCENT, null nếu không nêu.
  - minOrder: giá trị đơn tối thiểu (VND), null nếu không nêu.

Quy tắc bắt buộc:
- Mọi con số phải xuất hiện đúng trong nội dung trang. Không suy đoán, không tính toán lại.
- Không gộp nhiều khuyến mãi thành một. Không đưa quà tặng hay trả góp vào promotions.
- Giá viết dạng VND dưới dạng số nguyên, không có dấu phân cách.
