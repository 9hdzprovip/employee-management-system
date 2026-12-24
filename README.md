# Hệ thống quản lý nhân viên

Ứng dụng web quản lý nhân viên, chấm công và tính lương theo tháng. Đồ án Project I, kỳ 2025.1.

## Chức năng

- **Nhân viên**: thêm, sửa, xóa, tìm kiếm theo tên.
- **Chấm công**: nhập file Excel chấm công theo ngày, hệ thống tổng hợp thành số liệu tháng.
- **Lương**: tính lương tháng từ dữ liệu chấm công và lương cơ bản.
- **Thống kê**: tổng số nhân viên, 5 người tăng ca nhiều nhất, tổng quỹ lương.

## Công nghệ

| Thành phần | Công nghệ |
| --- | --- |
| Backend (`backend/`) | Java 17, Spring Boot 3.5, Spring Data JPA, Apache POI |
| Frontend (`frontend/`) | JavaScript thuần, Vite, Chart.js |
| Cơ sở dữ liệu | PostgreSQL |

## Chạy bằng Docker

Cách nhanh nhất, chỉ cần cài Docker Desktop. Từ thư mục gốc của dự án:

```powershell
docker compose up -d --build
```

Mở http://localhost:3000 trên trình duyệt. Bảng dữ liệu được tạo tự động ở lần chạy đầu tiên.

| Việc cần làm | Lệnh |
| --- | --- |
| Dừng, giữ nguyên dữ liệu | `docker compose down` |
| Dừng và **xóa toàn bộ dữ liệu** | `docker compose down -v` |
| Xem log backend | `docker compose logs -f backend` |
| Mở database bằng psql | `docker compose exec db psql -U postgres employee_management` |

Muốn đổi cổng hoặc mật khẩu database, sao chép `.env.example` thành `.env` rồi sửa trước lần chạy đầu tiên. Database trong Docker tách biệt với PostgreSQL cài trên máy.

Ứng dụng chưa có đăng nhập nên chỉ mở cho chính máy đang chạy. Không nên đưa lên mạng khi chưa bổ sung phần này.

## Chạy trực tiếp để phát triển

### Yêu cầu

- JDK 17 trở lên (đã thử với 21 và 25)
- Node.js 20.19 trở lên, hoặc 22.12 trở lên
- PostgreSQL

Không cần cài Maven vì dự án có sẵn Maven Wrapper. Các lệnh dưới đây dùng PowerShell trên Windows, chạy từ thư mục gốc của dự án.

### 1. Tạo cơ sở dữ liệu

```powershell
$env:PGCLIENTENCODING = "UTF8"
psql -U postgres -c "CREATE DATABASE employee_management"
psql -U postgres -d employee_management -f backend/QuanLyNhanVien.sql
```

Nếu database đã được tạo từ phiên bản cũ, chạy thêm lệnh sau để lưu được giờ tăng ca lẻ (ví dụ 2,5 giờ):

```powershell
psql -U postgres -d employee_management -f backend/migrations/001-overtime-hours-numeric.sql
```

Nếu máy báo không tìm thấy `psql`, hãy thêm thư mục `bin` của PostgreSQL vào `PATH`, ví dụ `C:\Program Files\PostgreSQL\18\bin`. Cũng có thể tạo database và chạy file SQL bằng pgAdmin.

### 2. Chạy backend

```powershell
cd backend
$env:SPRING_DATASOURCE_PASSWORD = "mật khẩu PostgreSQL của bạn"
.\mvnw.cmd spring-boot:run
```

Backend chạy tại http://localhost:8080. Biến môi trường trên thay cho mật khẩu mặc định trong `backend/src/main/resources/application.properties`, nên không cần sửa file này. Tên đăng nhập và địa chỉ database cũng đổi được tương tự bằng `SPRING_DATASOURCE_USERNAME` và `SPRING_DATASOURCE_URL`.

### 3. Chạy frontend

Mở một cửa sổ terminal khác:

```powershell
cd frontend
npm install
npm run dev
```

Mở http://localhost:5173 trên trình duyệt. Biểu đồ thống kê cần có kết nối mạng vì Chart.js được tải từ CDN.

### 4. Chạy test

```powershell
cd backend
.\mvnw.cmd test
```

Test dùng database H2 trong bộ nhớ nên không cần PostgreSQL.

## Quy trình sử dụng

1. Thêm nhân viên ở trang **Nhân viên**.
2. Vào trang **Chấm công**, chọn tháng và tải file Excel lên.
3. Vào trang **Lương**, chọn tháng và bấm **Tính lương**.
4. Xem kết quả tổng hợp ở trang **Thống kê**.

Tải lại file chấm công của một tháng sẽ thay toàn bộ dữ liệu chấm công của tháng đó. Sau khi tải lại, cần tính lương lại. Nếu file có lỗi, dữ liệu cũ được giữ nguyên.

### Định dạng file Excel

Dữ liệu nằm ở sheet đầu tiên. Dòng đầu là tiêu đề, các cột phải đúng thứ tự sau:

| Mã nhân viên | Ngày | Trạng thái | Giờ tăng ca |
| --- | --- | --- | --- |
| 1 | 2026-11-02 | WORK | 2 |
| 1 | 2026-11-03 | LEAVE | 0 |
| 2 | 2026-11-02 | ABSENT | 0 |

- **Ngày**: ô kiểu ngày của Excel, hoặc văn bản dạng `YYYY-MM-DD`. Mọi ngày phải thuộc tháng đã chọn.
- **Trạng thái**: `WORK` (đi làm), `LEAVE` (nghỉ có phép) hoặc `ABSENT` (nghỉ không phép).
- **Mã nhân viên**: phải có sẵn trong hệ thống.

### Công thức tính lương

```
Lương = (ngày làm + ngày nghỉ có phép) × lương cơ bản / 26
        + giờ tăng ca × 50.000
        - ngày nghỉ không phép × 100.000
        + 500.000 (phụ cấp đi lại)
```

## API

| Phương thức | Đường dẫn | Mô tả |
| --- | --- | --- |
| GET | `/employees` | Danh sách nhân viên |
| GET | `/employees/{id}` | Chi tiết một nhân viên |
| GET | `/employees/search?name=` | Tìm theo tên |
| POST | `/employees` | Thêm nhân viên |
| PUT | `/employees/{id}` | Cập nhật nhân viên, chỉ cần gửi các trường muốn đổi |
| DELETE | `/employees/{id}` | Xóa nhân viên cùng dữ liệu chấm công và lương |
| POST | `/attendance/upload` | Tải file chấm công (form-data: `file`, `month`) |
| GET | `/attendance?month=` | Chấm công theo tháng |
| POST | `/salary/calculate?month=` | Tính lương tháng |
| GET | `/salary?month=` | Bảng lương theo tháng |
| GET | `/stats/employees/total` | Tổng số nhân viên |
| GET | `/stats/attendance/top-overtime?month=` | 5 người tăng ca nhiều nhất |
| GET | `/stats/salary/total?month=` | Tổng quỹ lương |

Tham số `month` có dạng `YYYY-MM`, ví dụ `2026-11`.
