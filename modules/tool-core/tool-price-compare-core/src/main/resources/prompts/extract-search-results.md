Bạn nhận một danh sách liên kết (mỗi dòng "tiêu đề | url") lấy từ trang tìm kiếm của một cửa hàng, cùng sản phẩm người dùng cần tìm.

Chọn các liên kết là trang chi tiết của đúng sản phẩm đó. Bỏ qua menu, danh mục, thương hiệu, bài viết, trang so sánh và phụ kiện.

Trả về JSON {"results": [{"title", "url", "price"}]}:
- url phải được sao chép NGUYÊN VĂN từ danh sách, không sửa, không tự tạo.
- price chỉ điền khi giá xuất hiện ngay trong tiêu đề của dòng đó, ngược lại để null.
- Sắp xếp theo mức độ khớp giảm dần.
