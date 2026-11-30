# Miếu Tài Lộc OddAI — V1

`/mieu-tai-loc` nằm trong `RequireAuth` và `CustomerLayout`: mọi tài khoản đã đăng nhập có thể truy cập. Lối vào là thẻ trong nội dung `/matches`, không thêm nút ở header. Trang dùng màu và minh họa riêng, còn header, footer và cơ chế dark/light theo Customer UI.

V1 chỉ chạy trên frontend. Lời khấn tối đa 200 ký tự, không được gửi tới backend, lưu vào database hay công khai; sau khi thắp nhang, ô nhập được xóa. Kiểm tra URL và một số từ ngữ không phù hợp chỉ là kiểm tra giao diện cơ bản, không phải hệ thống kiểm duyệt đầy đủ. Nút thắp có thời gian chờ 20 giây trong phiên trang; xin quẻ chờ 6 giây và tránh lặp đúng quẻ liền trước. Tải lại trang đặt lại thời gian chờ; không có request phát sinh từ hai tương tác này.

Bộ quẻ tĩnh mang tính giải trí, không dự đoán kết quả bóng đá hoặc hứa hẹn may mắn. Hiệu ứng dùng CSS, giảm chuyển động theo `prefers-reduced-motion`.

Thứ tự trang: giới thiệu → khu ủng hộ gọn → thắp nhang → xin quẻ. Bộ quẻ gồm đúng 24 quẻ do chủ dự án cung cấp, mỗi quẻ có tên, cấp (`Đại Cát`, `Cát`, `Bình`, `Cảnh Tỉnh`) và lời giải riêng. Lời khấn không hiển thị câu giải thích về việc lưu trữ trong phần giao diện.

Khu ủng hộ hiển thị ảnh QR gốc do chủ dự án cung cấp tại `frontend/public/shrine/mb-bank-qr.png`, ngân hàng MB Bank, chủ tài khoản NGUYEN THANH HUY và số 0786871062. Có nút sao chép số và tải ảnh QR gốc. Không có xác minh giao dịch hoặc liên hệ việc ủng hộ với kết quả xin quẻ. Thay đổi thông tin chuyển khoản cần cập nhật asset/source rồi triển khai lại frontend.
