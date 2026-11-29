# User và xác thực V1

## Quyết định đã triển khai

- Mọi API nghiệp vụ yêu cầu `Authorization: Bearer <JWT>`. Chỉ `POST /api/auth/register`, `POST /api/auth/login` và `GET /actuator/health` không yêu cầu token. Tên đường dẫn `/api/public/**` được giữ để không đổi contract cũ nhưng không còn cho truy cập ẩn danh.
- JWT HS256 có hạn 24 giờ, không có refresh token. Claim `iss` là URI `https://football-ai.local`; secret lấy từ `JWT_SECRET` (ít nhất 32 byte UTF-8). Backend đối chiếu User và `updated_at` trong database trên mỗi request, dùng role và status hiện tại. Block, đổi role, đổi mật khẩu và logout thu hồi toàn bộ JWT đã phát cho User.
- Bảng `users` có đúng `id`, `username`, `password_hash`, `role`, `status`, `created_at`, `updated_at`. Username duy nhất không phân biệt hoa/thường; mật khẩu BCrypt. Role: `ADMIN`, `EXPERT`, `CUSTOMER`. Status: `ACTIVE`, `BLOCKED`.
- Mật khẩu **mới** khi đăng ký, Admin tạo User, đổi mật khẩu hoặc đặt lại mật khẩu phải dài 6–12 ký tự, có ít nhất một chữ cái và một chữ số; không bắt buộc chữ hoa, chữ thường hay ký tự đặc biệt. Login chỉ kiểm tra mật khẩu đã lưu, không áp quy tắc tạo mới lên tài khoản cũ. Database chỉ lưu BCrypt hash nên không thể kiểm tra độ dài/thành phần mật khẩu gốc bằng `CHECK`; quy tắc được kiểm tra ở DTO, service và frontend. Không đổi schema.
- Admin đầu tiên được tạo khi bảng User trống và đã đặt đồng thời `BOOTSTRAP_ADMIN_USERNAME`, `BOOTSTRAP_ADMIN_PASSWORD`. Sau lần khởi tạo, bỏ hai biến này khỏi môi trường chạy. Không lưu credential thật vào Git.
- Logout thu hồi token của tất cả thiết bị của User. Chưa có refresh token, email/OTP hay tự khôi phục mật khẩu. Expert có quyền đọc như Customer; chưa có quyền chuyên biệt.
- Chỉ `POST /api/auth/register` được giới hạn theo IP: tối đa 40 yêu cầu đến backend và 5 tài khoản tạo thành công trong cửa sổ 24 giờ. Yêu cầu sai dữ liệu hoặc trùng username vẫn tính là một lượt thử, không tính là tạo thành công. Backend trả HTTP 429 và `Retry-After` khi vượt ngưỡng. Nginx bổ sung giới hạn ngắn hạn 1 request/phút/IP với burst 2, cũng trả 429. Nginx ghi đè `X-Real-IP`; backend chỉ tin header này khi `REGISTRATION_TRUST_PROXY_HEADER=true` (Compose), còn chạy IDE dùng địa chỉ kết nối trực tiếp. Database chỉ lưu mã HMAC của IP trong `registration_rate_limits`; khóa HMAC dùng `JWT_SECRET` với tiền tố riêng, không lưu IP thô. Hàng bộ đếm cũ được xóa định kỳ.
- Trang đăng nhập và đăng ký có liên kết hỗ trợ Admin. Trang đăng ký hiển thị thông báo khi nhận HTTP 429. Chưa triển khai ghi nhớ mật khẩu hoặc giữ đăng nhập sau khi đóng trình duyệt.

## API

| Method | Endpoint | Quyền | Nội dung |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | Ẩn danh | `{username,password}`; luôn tạo CUSTOMER, ACTIVE |
| POST | `/api/auth/login` | Ẩn danh | `{username,password}`; trả `{accessToken,tokenType,expiresAt}` |
| GET | `/api/auth/me` | Đăng nhập | User hiện tại, không có hash |
| PUT | `/api/auth/password` | Đăng nhập | `{currentPassword,newPassword}`; thu hồi token cũ |
| POST | `/api/auth/logout` | Đăng nhập | Thu hồi tất cả token |
| GET | `/api/admin/users` | ADMIN | `search`, `role`, `status`, `page`, `size`; PagedModel |
| GET | `/api/admin/users/{id}` | ADMIN | Chi tiết User |
| POST | `/api/admin/users` | ADMIN | `{username,password,role}` |
| PUT | `/api/admin/users/{id}` | ADMIN | `{username,role}` |
| PATCH | `/api/admin/users/{id}/status` | ADMIN | `{status}` |
| PUT | `/api/admin/users/{id}/password` | ADMIN | `{password}` |
| DELETE | `/api/admin/users/{id}` | ADMIN | Xóa User |

Customer và Expert được đọc `/api/public/**` và `GET /api/competition-seasons` để lọc danh sách trận. Toàn bộ API quản trị bóng đá, User và Swagger yêu cầu Admin. Backend từ chối endpoint chưa khai báo quyền. Phía UI, `/matches` và mọi trang chi tiết yêu cầu đăng nhập; `/dashboard/**` và `/template-ui` yêu cầu Admin.
