# Hệ thống quản lý nhân viên

Ứng dụng web quản lý nhân viên, chấm công và tính lương theo tháng, có đăng nhập và phân quyền. Đồ án Project I, kỳ 2025.1.

## Chức năng

- **Tổng quan**: việc còn phải làm trong tháng, quỹ lương cả năm, nghỉ không phép, tăng ca nhiều nhất, số người theo chức vụ.
- **Nhân viên**: thêm, sửa, cho nghỉ việc (vẫn giữ chấm công và lương cũ), lọc theo chức vụ, tìm theo tên, mã hoặc số điện thoại (gõ không dấu cũng được).
- **Phòng ban**: tạo phòng ban, chọn trưởng phòng, lọc nhân viên theo phòng ban.
- **Hợp đồng**: loại, thời hạn, ngày chấm dứt, nhắc hợp đồng sắp hoặc đã hết hạn.
- **Hồ sơ**: CCCD, tài khoản ngân hàng, mã số thuế và người phụ thuộc của từng nhân viên.
- **Ngày lễ**: danh sách ngày nghỉ lễ theo năm.
- **Chấm công**: nhập file Excel chấm công theo ngày, hệ thống tổng hợp thành số liệu tháng.
- **Bảng lương**: tính lương tháng từ chấm công và lương cơ bản, chốt lương, xuất bảng lương Excel và phiếu lương PDF.
- **Cấu hình lương**: số ngày công chuẩn, tiền tăng ca, tiền phạt và phụ cấp, đổi theo tháng.
- **Tài khoản**: tạo, khóa, phân quyền, đặt lại mật khẩu.
- **Phòng tôi quản lý**: trưởng phòng xem ngày công của người trong phòng mình.
- **Lương của tôi**: nhân viên tự xem ngày công, lương và hồ sơ của mình, tải phiếu lương.

### Phân quyền

| Quyền | Được làm |
| --- | --- |
| Quản trị viên (`ADMIN`) | Mọi việc của Nhân sự, thêm quản lý tài khoản |
| Nhân sự (`HR`) | Quản lý nhân viên, chấm công, bảng lương, xem tổng quan |
| Nhân viên (`EMPLOYEE`) | Chỉ xem hồ sơ, chấm công và lương của mình |

Trưởng phòng không phải một quyền riêng: ai đang được chọn làm trưởng phòng ở trang Phòng ban thì xem thêm được ngày công của người trong phòng đó, nhưng không xem được lương và giấy tờ của họ.

## Công nghệ

| Thành phần | Công nghệ |
| --- | --- |
| Backend (`backend/`) | Java 17, Spring Boot 3.5, Spring Security, Spring Data JPA, Flyway, Apache POI |
| Frontend (`frontend/`) | React 19, React Router, TanStack Query, Vite |
| Cơ sở dữ liệu | PostgreSQL |

## Chạy bằng Docker

Cách nhanh nhất, chỉ cần cài Docker Desktop. Từ thư mục gốc của dự án:

```powershell
docker compose up -d --build
```

Mở http://localhost:3000 trên trình duyệt. Bảng dữ liệu được tạo tự động ở lần chạy đầu tiên.

### Đăng nhập lần đầu

Lần chạy đầu tiên tạo sẵn tài khoản `admin` với mật khẩu ngẫu nhiên, chỉ in **một lần** trong log:

```powershell
docker compose logs backend | Select-String "admin"
```

Đăng nhập xong nên đổi mật khẩu ngay. Muốn tự đặt mật khẩu này, điền `ADMIN_PASSWORD` trong file `.env` trước lần chạy đầu tiên.

### Lệnh thường dùng

| Việc cần làm | Lệnh |
| --- | --- |
| Dừng, giữ nguyên dữ liệu | `docker compose down` |
| Dừng và **xóa toàn bộ dữ liệu** | `docker compose down -v` |
| Xem log backend | `docker compose logs -f backend` |
| Mở database bằng psql | `docker compose exec db psql -U postgres employee_management` |

Muốn đổi cổng hoặc mật khẩu, sao chép `.env.example` thành `.env` rồi sửa trước lần chạy đầu tiên.

### Xem database bằng pgAdmin

Database nằm trong Docker, tách biệt với PostgreSQL cài trên máy. Trong pgAdmin, chọn **Register > Server** rồi điền:

| Mục | Giá trị |
| --- | --- |
| Host | `localhost` |
| Port | `5434` |
| Database | `employee_management` |
| Username | `postgres` |
| Password | `postgres`, hoặc giá trị `POSTGRES_PASSWORD` trong `.env` |

Ứng dụng và database chỉ mở cho chính máy đang chạy. Nếu đưa lên mạng, cần thêm HTTPS và đổi mật khẩu database.

## Chạy trực tiếp để phát triển

### Yêu cầu

- JDK 17 trở lên (đã thử với 21 và 25)
- Node.js 20.19 trở lên, hoặc 22.12 trở lên
- PostgreSQL

Không cần cài Maven vì dự án có sẵn Maven Wrapper. Các lệnh dưới đây dùng PowerShell trên Windows, chạy từ thư mục gốc của dự án.

### 1. Tạo cơ sở dữ liệu

```powershell
psql -U postgres -c "CREATE DATABASE employee_management"
```

Chỉ cần tạo database trống. Khi backend khởi động, Flyway tự tạo bảng, hoặc nâng cấp database của phiên bản cũ mà vẫn giữ dữ liệu.

Nếu máy báo không tìm thấy `psql`, hãy thêm thư mục `bin` của PostgreSQL vào `PATH`, ví dụ `C:\Program Files\PostgreSQL\18\bin`. Cũng có thể tạo database bằng pgAdmin.

### 2. Chạy backend

```powershell
cd backend
$env:SPRING_DATASOURCE_PASSWORD = "mật khẩu PostgreSQL của bạn"
.\mvnw.cmd spring-boot:run
```

Backend chạy tại http://localhost:8080. Ở lần chạy đầu, mật khẩu của tài khoản `admin` được in trong cửa sổ này; muốn tự đặt thì gán `$env:APP_ADMIN_PASSWORD` trước khi chạy. Biến môi trường trên thay cho mật khẩu mặc định trong `backend/src/main/resources/application.properties`, nên không cần sửa file này. Tên đăng nhập và địa chỉ database cũng đổi được tương tự bằng `SPRING_DATASOURCE_USERNAME` và `SPRING_DATASOURCE_URL`.

### 3. Chạy frontend

Mở một cửa sổ terminal khác:

```powershell
cd frontend
npm install
npm run dev
```

Mở http://localhost:5173 trên trình duyệt.

### 4. Chạy test

```powershell
cd backend
.\mvnw.cmd test
```

Test dùng database H2 trong bộ nhớ nên không cần PostgreSQL.

## Quy trình sử dụng

1. Thêm nhân viên ở trang **Nhân viên**.
2. Vào trang **Chấm công**, chọn tháng cạnh tiêu đề và bấm **Nhập từ Excel**.
3. Vào trang **Bảng lương** và bấm **Tính lương**.
4. Kiểm tra xong thì bấm **Chốt lương**. Từ đó không tính lại hay tải lại chấm công được nữa, trừ khi quản trị viên mở lại.
5. Xem kết quả ở trang **Tổng quan**.
6. Nếu muốn nhân viên tự xem lương, tạo tài khoản cho họ ở trang **Tài khoản**.

Tải lại file chấm công của một tháng sẽ thay toàn bộ dữ liệu chấm công của tháng đó. Sau khi tải lại, cần tính lương lại. Nếu file có lỗi, dữ liệu cũ được giữ nguyên.

Bấm vào tên một người ở trang **Chấm công** để xem từng ngày. Tháng nhập từ khi hệ thống chỉ lưu số tổng sẽ không có từng ngày, trừ khi tải lại file.

### Định dạng file Excel

Dữ liệu nằm ở sheet đầu tiên. Dòng đầu là tiêu đề, các cột phải đúng thứ tự sau:

| Mã nhân viên | Ngày | Trạng thái | Giờ tăng ca |
| --- | --- | --- | --- |
| 1 | 2026-11-02 | WORK | 2 |
| 1 | 2026-11-03 | LEAVE | 0 |
| 2 | 2026-11-02 | ABSENT | 0 |

- **Ngày**: ô kiểu ngày của Excel, hoặc văn bản dạng `YYYY-MM-DD`. Mọi ngày phải thuộc tháng đã chọn.
- **Mỗi nhân viên chỉ có một dòng cho mỗi ngày.** Giờ tăng ca từ 0 đến 24.
- **Trạng thái**: `WORK` (đi làm), `LEAVE` (nghỉ có phép) hoặc `ABSENT` (nghỉ không phép).
- **Mã nhân viên**: phải có sẵn trong hệ thống. Người đã nghỉ việc không được có dòng sau ngày làm việc cuối cùng.

### Công thức tính lương

Lương cơ bản áp dụng trọn tháng, kể từ tháng được chọn khi đổi lương. Tính lại một tháng cũ vẫn dùng mức lương của tháng đó.

Các con số dưới đây là mức ban đầu, quản trị viên đổi được theo tháng ở trang **Cấu hình lương**.

```
Lương = (ngày làm + ngày nghỉ có phép) × lương cơ bản / 26
        + giờ tăng ca × 50.000
        - ngày nghỉ không phép × 100.000
        + 500.000 (phụ cấp đi lại)
```

## API

Mọi API đều cần đăng nhập, trừ `/auth/login`. Yêu cầu làm thay đổi dữ liệu phải gửi header `X-XSRF-TOKEN` lấy từ cookie `XSRF-TOKEN`.

| Phương thức | Đường dẫn | Mô tả |
| --- | --- | --- |
| POST | `/auth/login` | Đăng nhập (form: `username`, `password`) |
| POST | `/auth/logout` | Đăng xuất |
| GET | `/auth/me` | Tài khoản đang đăng nhập, `managesTeam` cho biết có đang là trưởng phòng |
| PUT | `/auth/password` | Đổi mật khẩu của mình |
| GET | `/me/profile`, `/me/attendance`, `/me/salary` | Hồ sơ, chấm công, lương của mình |
| GET | `/me/attendance/days?month=` | Chấm công từng ngày của mình |
| GET | `/me/payslip?month=` | Phiếu lương PDF của mình |
| GET | `/me/personal-info`, `/me/dependents` | Giấy tờ (chỉ hiện 4 số cuối) và người phụ thuộc của mình |
| GET | `/team/members` | Người trong các phòng mình quản lý (chỉ trưởng phòng) |
| GET | `/team/attendance?month=` | Chấm công tháng của họ |
| GET | `/team/attendance/days?employeeId=&month=` | Chấm công từng ngày của một người trong số đó |
| GET, POST | `/accounts` | Danh sách, thêm tài khoản (chỉ `ADMIN`) |
| PUT, DELETE | `/accounts/{id}` | Sửa, xóa tài khoản (chỉ `ADMIN`) |
| PUT | `/accounts/{id}/password` | Đặt lại mật khẩu (chỉ `ADMIN`) |
| GET | `/employees` | Danh sách nhân viên |
| GET | `/employees/{id}` | Chi tiết một nhân viên |
| GET | `/employees/search?name=` | Tìm theo tên |
| POST | `/employees` | Thêm nhân viên |
| PUT | `/employees/{id}` | Cập nhật nhân viên, chỉ cần gửi các trường muốn đổi; `departmentId` bằng 0 là bỏ khỏi phòng ban |
| GET, PUT | `/employees/{id}/base-salaries` | Xem, thêm hoặc sửa mức lương cơ bản (`effectiveMonth`, `amount`) |
| DELETE | `/employees/{id}/base-salaries/{month}` | Xóa một mức lương cơ bản |
| POST | `/employees/{id}/resign` | Cho nghỉ việc (`lastWorkDate`), khóa tài khoản nhân viên |
| POST | `/employees/{id}/reinstate` | Nhận lại làm việc (`status`: `ACTIVE` hoặc `PROBATION`) |
| DELETE | `/employees/{id}` | Xóa hồ sơ nhập nhầm, chỉ khi chưa có chấm công và lương |
| GET, PUT | `/employees/{id}/profile` | Giấy tờ, tài khoản ngân hàng. PUT thay toàn bộ, trường trống bị xóa |
| GET, POST | `/employees/{id}/dependents` | Danh sách, thêm người phụ thuộc |
| PUT, DELETE | `/employees/{id}/dependents/{dependentId}` | Sửa, xóa người phụ thuộc |
| GET, POST | `/contracts` | Danh sách, thêm hợp đồng |
| PUT, DELETE | `/contracts/{id}` | Sửa, xóa hợp đồng |
| GET | `/contracts/expiring?days=` | Hợp đồng sắp hoặc đã hết hạn mà chưa ký mới (mặc định 30 ngày) |
| GET | `/contracts/terminated-without-successor?days=` | Hợp đồng đã chấm dứt mà người đó vẫn làm và chưa ký mới |
| GET, POST | `/holidays` | Ngày lễ của một năm (`?year=`), thêm ngày lễ |
| PUT, DELETE | `/holidays/{id}` | Sửa, xóa ngày lễ |
| POST | `/holidays/copy-fixed?year=` | Chép các ngày cố định theo dương lịch từ năm trước |
| GET, POST | `/departments` | Danh sách, thêm phòng ban (`name`, `managerId`) |
| PUT, DELETE | `/departments/{id}` | Sửa, xóa phòng ban |
| POST | `/attendance/upload` | Tải file chấm công (form-data: `file`, `month`) |
| GET | `/attendance?month=` | Chấm công theo tháng |
| GET | `/attendance/days?employeeId=&month=` | Chấm công từng ngày của một người |
| POST | `/salary/calculate?month=` | Tính lương tháng |
| GET | `/salary?month=` | Bảng lương theo tháng |
| GET | `/salary/status?month=` | Tháng đã chốt chưa, ai chốt, lúc nào |
| POST | `/salary/close?month=&total=` | Chốt bảng lương, `total` là tổng quỹ lương đã xem |
| POST | `/salary/reopen?month=` | Mở lại bảng lương đã chốt (chỉ `ADMIN`) |
| GET | `/salary/export?month=` | Bảng lương Excel |
| GET | `/salary/payslip?month=&employeeId=` | Phiếu lương PDF của một người |
| GET | `/payroll-settings` | Lịch sử cấu hình lương |
| GET | `/payroll-settings/effective?month=` | Cấu hình áp dụng cho một tháng |
| PUT | `/payroll-settings` | Thêm hoặc sửa mức của một tháng (chỉ `ADMIN`) |
| DELETE | `/payroll-settings/{YYYY-MM}` | Xóa một mức (chỉ `ADMIN`) |
| GET | `/audit-logs?group=&from=&to=&page=&size=` | Nhật ký đổi lương và đổi quyền, mới nhất trước, mọi tham số đều tùy chọn (chỉ `ADMIN`) |
| GET | `/stats/employees/total` | Số nhân viên đang làm việc |
| GET | `/stats/attendance/top-overtime?month=` | 5 người tăng ca nhiều nhất |
| GET | `/stats/salary/total?month=` | Tổng quỹ lương |

Tham số `month` có dạng `YYYY-MM`, ví dụ `2026-11`.
