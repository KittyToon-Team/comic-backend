# comic-backend

API đọc truyện tranh: Spring Boot, Java 21, SQL Server.

## Cài đặt lần đầu

1. Chạy `src/main/java/org/example/comicbackend/db/WebComicsDB` trên SQL Server.
   **Cảnh báo:** script này XÓA database `WebComicsDB` cũ rồi tạo lại.
2. Chạy tiếp `src/main/java/org/example/comicbackend/db/migration_points_wallet.sql`.
3. Copy `application-local.properties.example` thành `application-local.properties` và điền mật khẩu DB, `jwt.secret`.
4. Chạy `./mvnw spring-boot:run` (Windows: `mvnw.cmd spring-boot:run`) tại thư mục chứa `pom.xml`.

API chạy ở http://localhost:8080.

## Biến môi trường (dùng trên server thay cho file local)

| Biến | Ý nghĩa |
|---|---|
| `DB_PASSWORD` | Mật khẩu SQL Server |
| `JWT_SECRET` | Chuỗi ngẫu nhiên, tối thiểu 32 ký tự |
| `PAYMENT_MOCK_ENABLED` | Mặc định `false`. Không bật trên server thật |

## Tài khoản mẫu (chỉ để phát triển)

`admin`, `docgia1`, `banned_user` (bị khóa). Mật khẩu: `Dev@12345`.

## Đang dùng database cũ?

Đăng nhập không còn chấp nhận mật khẩu lưu dạng chữ thường (plaintext). Tài khoản nào chưa được mã hóa BCrypt
(cột `password` không bắt đầu bằng `$2`) cần được đặt lại mật khẩu trong database.
