# Tạm ngừng website production

Ngày 05/12/2026, theo yêu cầu của chủ dự án, host Nginx trên VPS đã được chuyển sang trả trang [maintenance.html](maintenance.html) với HTTP 503 cho mọi đường dẫn HTTPS của `oddai.cloud`. `www.oddai.cloud` chuyển về tên miền chính. Mọi yêu cầu đăng nhập, API và WebSocket từ Internet đều bị chặn ở lớp Nginx trước khi tới ứng dụng. Container và dữ liệu PostgreSQL được giữ nguyên.

- File trang trên VPS: `/var/www/oddai/maintenance.html`.
- Cấu hình đang chạy: `/etc/nginx/sites-available/oddai.cloud`.
- Bản sao cấu hình trước khi tạm ngừng: `/etc/nginx/sites-available/oddai.cloud.bak-maintenance-20261205`.

Trong server HTTPS, cấu hình tạm ngừng thay thế `location /` proxy tới frontend bằng:

```nginx
error_page 503 /maintenance.html;
add_header Cache-Control "no-store" always;
add_header Retry-After "3600" always;

location = /maintenance.html {
    root /var/www/oddai;
    internal;
}

location / {
    return 503;
}
```

Chỉ mở lại website khi chủ dự án xác nhận phạm vi được phép hoạt động. Trước khi khôi phục cấu hình proxy, kiểm tra yêu cầu của cơ quan có thẩm quyền và kiểm tra lại `nginx -t`. Không xóa database hoặc thay đổi volume để tạm ngừng website.
