# Chat chung realtime V1

## Phạm vi đã triển khai

- Một phòng chat văn bản mở bằng popup trên các trang Customer; chỉ tài khoản đăng nhập được xem/gửi.
- Mỗi tin tối đa 500 ký tự Unicode, tồn tại 24 giờ. Chỉ tin lưu thành công mới tăng bộ đếm.
- Giới hạn theo tài khoản: 1 tin/5 giây, 30 tin trong cửa sổ 60 phút tính từ tin đầu tiên, 100 tin trong cửa sổ 24 giờ tính từ tin đầu tiên. Toàn phòng có trần 10 tin/giây trên backend instance hiện tại.
- Chưa có ảnh, file, chat riêng, trạng thái đang gõ hoặc quyền xóa tin thủ công.

## Lưu trữ

Migration V12 tạo `chat_messages` (`id`, `user_id`, `client_message_id`, `content`, `created_at`) và `chat_rate_limits` (một hàng cho mỗi người gửi, gồm thời điểm/bộ đếm 5 giây, giờ và ngày). Khóa `(user_id, client_message_id)` chống lưu trùng khi client gửi lại. Xóa User làm mất tin và bộ đếm của User đó. Lịch sử chỉ trả tin trong 24 giờ; job mỗi 10 phút xóa tin cũ theo tối đa 10 lô, mỗi lô 1.000 tin.

## Contract

- `GET /api/chat/messages?beforeId=<id>&size=30`: yêu cầu JWT; `beforeId` tùy chọn, `size` từ 1 đến 50. Trả `{messages,hasMore}`; `messages` xếp từ cũ đến mới, mỗi tin gồm `id,userId,username,role,clientMessageId,content,createdAt`. `role` lấy từ tài khoản hiện tại của người gửi (`ADMIN`, `EXPERT`, `CUSTOMER`) để hiển thị nhãn trong chat.
- `POST /api/chat/messages`: yêu cầu JWT, nhận `{clientMessageId,content}` và trả tin đã lưu. Gửi qua HTTP để thao tác vẫn hoạt động khi WebSocket chưa kết nối. Tin mới được phát đến các kết nối WebSocket đang mở. Lỗi giới hạn trả HTTP 429 kèm `code` và `retryAfterSeconds`.
- `GET /api/chat/ws`: WebSocket qua Nginx. Handshake chỉ cùng origin; client gửi `{type:"AUTH",token:"<JWT>"}` ngay sau khi kết nối. Trước `AUTH_OK`, server không nhận gửi tin. Không xác thực trong 5 giây thì đóng kết nối. Backend kiểm tra lại JWT khi gửi và định kỳ khi kết nối mở. Tối đa 2 kết nối đã xác thực mỗi tài khoản và 200 kết nối toàn backend.
- Gửi `{type:"SEND",clientMessageId:"<UUID>",content:"..."}`. Sau khi lưu, người gửi nhận `{type:"SENT",message:{...}}`, các kết nối khác nhận `{type:"MESSAGE",message:{...}}`. Gửi lại cùng `clientMessageId` trả `SENT` cho tin cũ, không phát lại.
- Khi vượt giới hạn, server gửi `{type:"ERROR",code:"TOO_FAST|HOURLY_LIMIT|DAILY_LIMIT|ROOM_BUSY",retryAfterSeconds:<n>}`. Các lỗi đầu vào dùng `INVALID_MESSAGE`. Client giữ nội dung đang soạn khi nhận lỗi.
- Client gửi `PING` mỗi 45 giây và nhận `PONG` để giữ kết nối qua Nginx. Đóng popup sẽ đóng WebSocket. Khi kết nối lại, tải lại lịch sử mới nhất và loại tin trùng theo ID. Mã tin phía frontend tạo từ `crypto.getRandomValues()` để gửi được cả khi truy cập qua HTTP bằng IP mạng nội bộ.
- Proxy Vite giữ nguyên `Host` cho riêng `/api/chat/ws` để kiểm tra cùng origin của WebSocket khớp với `Origin` trình duyệt. Khi kết nối realtime gián đoạn, client tiếp tục thử lại theo khoảng chờ tăng dần; gửi HTTP vẫn hoạt động.

## Hiệu suất

HTTP phân trang lịch sử bằng cursor `id`, tối đa 50 tin/lần. WebSocket chỉ phát tin mới; backend không giữ lịch sử trong RAM. Mỗi kết nối có bộ đệm gửi và thời hạn gửi giới hạn. Một backend instance đang phát tin trực tiếp, không dùng Redis hoặc broker. Nếu triển khai nhiều backend instance, cần bổ sung cơ chế phát tin giữa các instance trước khi mở rộng ngang.
