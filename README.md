# StaffRoll

Nhân sự, chấm công và tiền lương trong một chỗ. Ứng dụng web quản lý nhân viên, chấm công và tính lương theo tháng, có đăng nhập và phân quyền. Đồ án Project I, kỳ 2025.1.

## Chức năng

- **Tổng quan**: việc còn phải làm trong tháng, quỹ lương cả năm, nghỉ không phép, tăng ca nhiều nhất, số người theo chức vụ.
- **Nhân viên**: thêm, sửa, cho nghỉ việc (vẫn giữ chấm công và lương cũ), lọc theo chức vụ, tìm theo tên, mã hoặc số điện thoại (gõ không dấu cũng được).
- **Phòng ban**: tạo phòng ban, chọn trưởng phòng, lọc nhân viên theo phòng ban.
- **Hợp đồng**: loại, thời hạn, ngày chấm dứt, nhắc hợp đồng sắp hoặc đã hết hạn.
- **Hồ sơ**: CCCD, tài khoản ngân hàng, mã số thuế và người phụ thuộc của từng nhân viên.
- **Ngày lễ**: danh sách ngày nghỉ lễ theo năm.
- **Nghỉ phép**: nhân viên gửi đơn, trưởng phòng hoặc nhân sự duyệt, số phép còn lại tự tính. Đơn đã duyệt tự vào chấm công.
- **Tăng ca**: nhân viên gửi đơn theo ngày, trưởng phòng hoặc nhân sự duyệt. Chỉ trả tiền cho giờ được duyệt và thực sự có làm, cảnh báo khi vượt mức giờ làm thêm của luật.
- **Chấm công**: nhập file xuất từ máy chấm công, hệ thống tự ghép giờ vào, giờ ra và chỉ để lại các ngày bất thường cần kiểm tra. Cũng nhập được file Excel đã tổng hợp sẵn.
- **Bảng lương**: tính lương tháng từ chấm công, lương cơ bản, phụ cấp, thưởng và khấu trừ; trừ bảo hiểm bắt buộc và thuế thu nhập cá nhân; xem từng khoản, thêm một khoản thưởng hay phụ cấp cho nhiều người cùng lúc, chốt lương, xuất bảng lương Excel và phiếu lương PDF.
- **Cấu hình lương**: số ngày công chuẩn, hệ số tăng ca, phụ cấp đi lại, mức trần bảo hiểm và mức giảm trừ thuế, đổi theo tháng.
- **Tài khoản**: tạo, khóa, phân quyền, đặt lại mật khẩu. Quên mật khẩu thì tự đặt lại bằng link gửi qua email.
- **Thông báo qua email**: kết quả duyệt đơn và tin có phiếu lương, nếu có cấu hình máy chủ thư.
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

### Gửi email

Mặc định hệ thống không gửi thư, và người quên mật khẩu phải nhờ quản trị viên. Muốn bật thì điền các dòng `MAIL_...` trong `.env` rồi chạy lại `docker compose up -d`. Với Gmail, `MAIL_PASSWORD` là [mật khẩu ứng dụng](https://support.google.com/accounts/answer/185833), không phải mật khẩu Gmail. `APP_URL` phải là địa chỉ người dùng gõ vào trình duyệt, vì link trong thư lấy từ đó.

Thư chỉ gửi tới email của **tài khoản**, do chủ tài khoản hoặc quản trị viên đặt, không dùng email trong hồ sơ nhân viên.

Để xem thử mà không gửi thư thật, dùng hộp thư giả: điền vào `.env`

```
MAIL_HOST=mailpit
MAIL_PORT=1025
MAIL_FROM=nhansu@example.com
MAIL_STARTTLS=false
```

rồi chạy `docker compose --profile mail up -d` và mở http://localhost:8025.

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
2. Vào trang **Chấm công**, chọn tháng cạnh tiêu đề và bấm **Nhập từ máy chấm công**. Xem trước kết quả rồi mới bấm nhập. Nếu đã tổng hợp ngày công bằng Excel thì bấm **Nhập Excel đã tổng hợp**.
3. Bấm **Xem các ngày này** để xử lý các ngày cần kiểm tra. Còn ngày chưa kiểm tra thì chưa chốt lương được.
4. Vào trang **Bảng lương** và bấm **Tính lương**.
5. Kiểm tra xong thì bấm **Chốt lương**. Từ đó không tính lại, sửa hay tải lại chấm công được nữa, trừ khi quản trị viên mở lại.
6. Xem kết quả ở trang **Tổng quan**.
7. Nếu muốn nhân viên tự xem lương, tạo tài khoản cho họ ở trang **Tài khoản**.

Sau khi nhập hoặc sửa chấm công, cần tính lương lại. Nếu file có lỗi, dữ liệu cũ được giữ nguyên.

Bấm vào tên một người ở trang **Chấm công** để xem từng ngày, bấm vào một ngày để sửa. Tháng nhập từ khi hệ thống chỉ lưu số tổng sẽ không có từng ngày và không sửa được, trừ khi tải lại file Excel đã tổng hợp.

### Nhập từ máy chấm công

File có thể gồm mọi lần chấm từ khi lắp máy: hệ thống chỉ lấy tháng đang chọn, các tháng khác được bỏ qua. Nhận các dạng sau (Excel dưới 10 MB, file chữ dưới 20 MB):

- **Excel** (`.xlsx`, `.xls`), sheet đầu tiên. Cột được tìm theo tên, không phân biệt hoa thường và dấu, dòng tiêu đề nằm trong 10 dòng đầu:

  | Dạng | Các cột |
  | --- | --- |
  | Mỗi lần chấm một dòng | Mã chấm công, Ngày giờ |
  | Ngày và giờ riêng | Mã chấm công, Ngày, Giờ |
  | Mỗi ngày một dòng | Mã chấm công, Ngày, Giờ vào, Giờ ra |

  Tên tiếng Anh thường gặp như `User ID`, `AC-No.`, `Date`, `Time`, `Clock In`, `Clock Out` cũng dùng được.
- **`attlog.dat`** của máy ZKTeco (hoặc `.txt` cùng dạng): mỗi dòng gồm mã, dấu tab, `2026-11-02 07:58:11`. Các cột sau bị bỏ qua.

Ngày là ô kiểu ngày của Excel, hoặc văn bản `2026-11-02` hay `02/11/2026` (ngày trước, tháng sau). Giờ là `07:58` hoặc `07:58:11`.

**Ghép người:** mã trong file được so với **Mã chấm công** ở hồ sơ nhân viên. Người chưa có mã chấm công thì so với mã nhân viên. Số 0 ở đầu không quan trọng: `00005` và `5` là một.

**Tính ngày công:** lần chấm đầu trong ngày là giờ vào, lần cuối là giờ ra; các lần cách nhau dưới 2 phút tính là một. Nếu chỉ có một lần thì tính là giờ vào hay giờ ra tùy nó gần giờ nào hơn. Giờ làm việc mặc định là 08:00–17:00 từ thứ hai đến thứ bảy, đổi bằng nút **Giờ làm việc**.

| Cần kiểm tra | Khi nào | Đang tính là |
| --- | --- | --- |
| Chỉ chấm một lần | Quên chấm vào hoặc chấm ra | Đi làm |
| Không chấm công | Ngày làm việc, có người khác chấm | Nghỉ không phép |
| Đi làm ngày nghỉ | Chấm vào ngày không phải ngày làm việc, hoặc ngày lễ | Đi làm |
| Về muộn | Ở lại từ 30 phút sau giờ làm mà không có đơn tăng ca được duyệt | Đi làm, chưa có giờ tăng ca |

- **Tăng ca:** ngày có đơn đã duyệt thì tự tính số giờ ở lại sau giờ làm, làm tròn xuống nửa giờ và không quá số giờ được duyệt. Ngày lễ và ngày nghỉ trong tuần thì tính cả thời gian có mặt. Không có đơn thì chỉ tính khi nhân sự nhập.
- Đi làm ngày nghỉ trong tuần mà không có đơn tăng ca thì phải kiểm tra. Có giờ tăng ca thì ngày đó chỉ được trả theo giờ, với hệ số ngày nghỉ. Để 0 giờ thì tính là đi làm bù, trả một ngày công thường.
- Đi muộn, về sớm quá 5 phút được ghi lại để xem, không trừ lương.
- File chỉ thay các ngày có người chấm công trong file, của những người có trong file, nên có thể nhập từng tuần. Ngày đã sửa tay được giữ nguyên.
- Người không có trong file không bị tính vắng. Ngày không ai chấm công coi như công ty nghỉ.
- **Ngày lễ** (trang Ngày lễ) rơi vào ngày làm việc: người có trong file mà không chấm công được tính nghỉ có phép. Đổi ngày lễ sau khi đã nhập thì nhập lại file. Ngày lễ liền trước lần chấm đầu tiên hoặc liền sau lần chấm cuối cùng của tháng, như 1/1 và 30/4, cũng được tính. Ngày lễ ở xa hơn thì bước xem trước sẽ nhắc.
- Chỉ hỗ trợ ca ngày. Ca qua đêm chưa dùng được, vì giờ ra rơi vào ngày hôm sau.

### Định dạng file Excel đã tổng hợp

File này thay **toàn bộ** chấm công của tháng, kể cả các ngày đã sửa tay.

Dữ liệu nằm ở sheet đầu tiên. Dòng đầu là tiêu đề, các cột phải đúng thứ tự sau:

| Mã nhân viên | Ngày | Trạng thái | Giờ tăng ca |
| --- | --- | --- | --- |
| 1 | 2026-11-02 | WORK | 2 |
| 1 | 2026-11-03 | LEAVE | 0 |
| 2 | 2026-11-02 | ABSENT | 0 |

- **Ngày**: ô kiểu ngày của Excel, hoặc văn bản dạng `YYYY-MM-DD`. Mọi ngày phải thuộc tháng đã chọn.
- **Mỗi nhân viên chỉ có một dòng cho mỗi ngày.** Giờ tăng ca từ 0 đến 24; nhiều hơn số giờ được duyệt thì phải xác nhận ngày đó trước khi chốt lương.
- **Trạng thái**: `WORK` (đi làm), `LEAVE` (nghỉ có phép) hoặc `ABSENT` (nghỉ không phép).
- **Mã nhân viên**: phải có sẵn trong hệ thống. Không được có dòng trước ngày vào làm hoặc sau ngày làm việc cuối cùng.

### Công thức tính lương

Lương cơ bản áp dụng trọn tháng, kể từ tháng được chọn khi đổi lương. Tính lại một tháng cũ vẫn dùng mức lương của tháng đó.

Quản trị viên đổi được các con số này theo tháng ở trang **Cấu hình lương**.

```
Thực nhận = (ngày làm + ngày nghỉ có phép) × lương cơ bản / 26
            + giờ tăng ca × lương giờ × 150% (ngày thường), 200% (ngày nghỉ) hoặc 300% (ngày lễ)
            + 500.000 (phụ cấp đi lại) + phụ cấp và thưởng riêng của từng người
            − bảo hiểm bắt buộc − thuế thu nhập cá nhân − khấu trừ
```

- **Ngày công:** ngày nghỉ không phép không được trả lương và không bị phạt thêm.
- **Lương giờ** = (lương cơ bản + phụ cấp lương) / 26 / 8. Phụ cấp lương là khoản được chọn "Tính vào lương đóng bảo hiểm và lương giờ tăng ca", như chức vụ, trách nhiệm.
- **Ngày nghỉ bù** (chọn ở trang Ngày lễ) tính tăng ca như ngày nghỉ. Tháng chỉ có số tổng thì mọi giờ tăng ca tính như ngày thường.
- **Bảo hiểm:** BHXH 8%, BHYT 1,5%, BHTN 1% của lương cơ bản và phụ cấp lương, không quá mức trần. Không trừ với hợp đồng thử việc riêng, hợp đồng dưới 1 tháng, và người có từ 14 ngày làm việc không hưởng lương trong tháng.
- **Công ty đóng thêm**, không trừ vào lương: BHXH 17,5% (gồm 0,5% tai nạn lao động, bệnh nghề nghiệp), BHYT 3%, BHTN 1% và kinh phí công đoàn 2%, trên cùng mức lương và mức trần. Người không phải đóng bảo hiểm tháng đó thì công ty cũng không đóng. Nhân sự xem ở trang Bảng lương và file Excel; nhân viên không thấy.
- **Thuế:** biểu lũy tiến 5 bậc trên thu nhập sau khi trừ bảo hiểm, 15,5 triệu cho bản thân và 6,2 triệu cho mỗi người phụ thuộc. Tiền tăng ca được miễn thuế. Hợp đồng thử việc hoặc dưới 3 tháng thì khấu trừ 10% nếu thu nhập từ 5 triệu.
- **Khấu trừ** (ví dụ tạm ứng) trừ sau thuế. Phụ cấp, thưởng và khấu trừ của từng người nhập ở trang Nhân viên hoặc Bảng lương.
- Người chưa có hợp đồng trong hệ thống được tính như hợp đồng dài hạn, nên cần nhập hợp đồng thử việc trước khi tính lương.

Cách tính này áp dụng từ tháng sau tháng chốt lương gần nhất, và không sớm hơn 7/2026. Các tháng trước đó giữ cách tính cũ: tăng ca 50.000 ₫/giờ, không trừ bảo hiểm và thuế.

**Chưa tự tính:** thuế của số giờ tăng ca vượt mức luật cho phép, quyết toán thuế cuối năm, bản cam kết để không bị khấu trừ 10%, và người được miễn đóng bảo hiểm như người đã nghỉ hưu.

**Cần cập nhật:** mức trần BHTN ban đầu là của vùng I năm 2026 (106,2 triệu). Lương tối thiểu tăng từ 1/2027, nên hãy thêm mức mới từ tháng đó (114 triệu với vùng I). Các con số lấy từ nguồn thứ cấp vào tháng 12/2026; hãy đối chiếu với văn bản gốc trước khi dùng để trả lương thật.

## API

Mọi API đều cần đăng nhập, trừ `/auth/login` và các đường dẫn ghi "không cần đăng nhập". Yêu cầu làm thay đổi dữ liệu phải gửi header `X-XSRF-TOKEN` lấy từ cookie `XSRF-TOKEN`.

| Phương thức | Đường dẫn | Mô tả |
| --- | --- | --- |
| POST | `/auth/login` | Đăng nhập (form: `username`, `password`) |
| POST | `/auth/logout` | Đăng xuất |
| GET | `/auth/me` | Tài khoản đang đăng nhập, `managesTeam` cho biết có đang là trưởng phòng |
| PUT | `/auth/password` | Đổi mật khẩu của mình |
| PUT | `/auth/email` | Đổi email nhận thư của mình (`currentPassword`, `email`; trống là không nhận nữa) |
| GET | `/auth/mail` | Hệ thống có gửi được thư không (không cần đăng nhập) |
| POST | `/auth/forgot-password` | Gửi link đặt lại mật khẩu (`username`), luôn trả lời giống nhau (không cần đăng nhập) |
| POST | `/auth/reset-password` | Đặt mật khẩu mới bằng mã trong link (`token`, `newPassword`; không cần đăng nhập) |
| GET | `/me/profile`, `/me/attendance`, `/me/salary` | Hồ sơ, chấm công, lương của mình |
| GET | `/me/attendance/days?month=` | Chấm công từng ngày của mình |
| GET | `/me/payslip?month=` | Phiếu lương PDF của mình |
| GET | `/me/personal-info`, `/me/dependents` | Giấy tờ (chỉ hiện 4 số cuối) và người phụ thuộc của mình |
| GET, POST | `/me/leave` | Số phép và đơn của mình trong một năm (`?year=`), gửi đơn nghỉ phép |
| POST | `/me/leave/{id}/cancel` | Rút đơn đang chờ, hoặc đơn đã duyệt mà chưa đến ngày nghỉ |
| GET, POST | `/me/overtime` | Đơn tăng ca của mình trong một năm (`?year=`), gửi đơn (`workDate`, `hours`, `reason`) |
| POST | `/me/overtime/{id}/cancel` | Rút đơn đang chờ, hoặc đơn đã duyệt mà chưa đến ngày tăng ca |
| GET, POST | `/me/profile-requests` | Các yêu cầu sửa thông tin của mình, gửi yêu cầu (`name`, `birthDate`, `phone`, `profile`, `note`, chỉ gửi trường cần sửa) |
| POST | `/me/profile-requests/{id}/cancel` | Rút yêu cầu đang chờ |
| GET | `/team/members` | Người trong các phòng mình quản lý (chỉ trưởng phòng) |
| GET | `/team/attendance?month=` | Chấm công tháng của họ |
| GET | `/team/attendance/days?employeeId=&month=` | Chấm công từng ngày của một người trong số đó |
| GET | `/team/leave?year=` | Đơn nghỉ phép của họ |
| POST | `/team/leave/{id}/decision` | Duyệt hoặc từ chối một đơn |
| GET | `/team/overtime?year=` | Đơn tăng ca của họ |
| POST | `/team/overtime/{id}/decision` | Duyệt hoặc từ chối một đơn |
| GET, POST | `/accounts` | Danh sách, thêm tài khoản (chỉ `ADMIN`) |
| PUT, DELETE | `/accounts/{id}` | Sửa, xóa tài khoản (chỉ `ADMIN`) |
| PUT | `/accounts/{id}/password` | Đặt lại mật khẩu (chỉ `ADMIN`) |
| GET | `/employees` | Danh sách nhân viên |
| GET | `/employees/{id}` | Chi tiết một nhân viên |
| GET | `/employees/search?name=` | Tìm theo tên |
| POST | `/employees` | Thêm nhân viên |
| PUT | `/employees/{id}` | Cập nhật nhân viên, chỉ cần gửi các trường muốn đổi; `departmentId` bằng 0 là bỏ khỏi phòng ban, `attendanceCode` rỗng là bỏ mã chấm công |
| GET, PUT | `/employees/{id}/base-salaries` | Xem, thêm hoặc sửa mức lương cơ bản (`effectiveMonth`, `amount`) |
| DELETE | `/employees/{id}/base-salaries/{month}` | Xóa một mức lương cơ bản |
| POST | `/employees/{id}/resign` | Cho nghỉ việc (`lastWorkDate`), khóa tài khoản nhân viên |
| POST | `/employees/{id}/reinstate` | Nhận lại làm việc (`status`: `ACTIVE` hoặc `PROBATION`) |
| DELETE | `/employees/{id}` | Xóa hồ sơ nhập nhầm, chỉ khi chưa có chấm công và lương |
| GET, PUT | `/employees/{id}/profile` | Giấy tờ, tài khoản ngân hàng. PUT thay toàn bộ, trường trống bị xóa |
| GET, POST | `/employees/{id}/dependents` | Danh sách, thêm người phụ thuộc |
| PUT, DELETE | `/employees/{id}/dependents/{dependentId}` | Sửa, xóa người phụ thuộc |
| GET, POST | `/employees/{id}/pay-items` | Danh sách, thêm phụ cấp, thưởng hoặc khấu trừ (`kind`: `ALLOWANCE`, `BONUS`, `DEDUCTION`) |
| PUT, DELETE | `/employees/{id}/pay-items/{itemId}` | Sửa, xóa một khoản |
| GET | `/employees/pay-items?month=` | Các khoản được tính trong một tháng, của mọi người |
| POST | `/employees/pay-items` | Thêm khoản cho nhiều người: `{items: [{employeeId, kind, name, amount, …}]}`. Có một người không thêm được thì không lưu gì |
| POST | `/employees/pay-items/delete` | Xóa nhiều khoản: `{ids: […]}` |
| GET, POST | `/contracts` | Danh sách, thêm hợp đồng |
| PUT, DELETE | `/contracts/{id}` | Sửa, xóa hợp đồng |
| GET | `/contracts/expiring?days=` | Hợp đồng sắp hoặc đã hết hạn mà chưa ký mới (mặc định 30 ngày) |
| GET | `/contracts/terminated-without-successor?days=` | Hợp đồng đã chấm dứt mà người đó vẫn làm và chưa ký mới |
| GET, POST | `/holidays` | Ngày lễ của một năm (`?year=`), thêm ngày lễ |
| PUT, DELETE | `/holidays/{id}` | Sửa, xóa ngày lễ |
| POST | `/holidays/copy-fixed?year=` | Chép các ngày cố định theo dương lịch từ năm trước |
| GET | `/leave?year=` | Đơn nghỉ phép của mọi người |
| POST | `/leave/{id}/decision`, `/leave/{id}/cancel` | Duyệt hoặc từ chối đơn, thu hồi đơn đã duyệt |
| GET | `/leave/balances?year=` | Số phép được hưởng, đã dùng và còn lại của từng người |
| PUT | `/leave/allowances` | Đặt riêng số phép của một người trong một năm |
| GET | `/overtime?year=` | Đơn tăng ca của mọi người |
| POST | `/overtime/{id}/decision`, `/overtime/{id}/cancel` | Duyệt hoặc từ chối đơn, thu hồi đơn đã duyệt |
| GET | `/profile-requests` | Yêu cầu sửa thông tin của nhân viên: mọi yêu cầu đang chờ, rồi đến các yêu cầu vừa xử lý |
| GET | `/profile-requests/waiting` | Tên những người đang chờ duyệt |
| POST | `/profile-requests/{id}/decision` | Duyệt (hồ sơ đổi ngay) hoặc từ chối kèm lý do (`approve`, `note`) |
| GET, POST | `/departments` | Danh sách, thêm phòng ban (`name`, `managerId`) |
| PUT, DELETE | `/departments/{id}` | Sửa, xóa phòng ban |
| POST | `/attendance/upload` | Tải file Excel đã tổng hợp (form-data: `file`, `month`) |
| POST | `/attendance/punches/preview` | Xem trước file của máy chấm công, không lưu (form-data: `file`, `month`) |
| POST | `/attendance/punches` | Nhập file của máy chấm công, trả về cùng bản tóm tắt |
| GET | `/attendance?month=` | Chấm công theo tháng |
| GET | `/attendance/review?month=` | Các ngày cần kiểm tra, số ngày đã sửa tay |
| GET | `/attendance/days?employeeId=&month=` | Chấm công từng ngày của một người |
| PUT | `/attendance/days` | Sửa hoặc thêm một ngày (`employeeId`, `date`, `status`, `checkIn`, `checkOut`, `overtimeHours`, `note`) |
| DELETE | `/attendance/days?employeeId=&date=` | Xóa một ngày |
| POST | `/attendance/days/confirm?employeeId=&date=` | Xác nhận một ngày cần kiểm tra là đúng |
| GET, PUT | `/attendance/schedule` | Giờ làm việc (`startTime`, `endTime`, `lateTolerance`, `workingDays`: `123456` là thứ hai đến thứ bảy) |
| POST | `/salary/calculate?month=` | Tính lương tháng |
| GET | `/salary?month=` | Bảng lương theo tháng, kèm từng khoản (`lines`) |
| GET | `/salary/status?month=` | Tháng đã chốt chưa, ai chốt, lúc nào |
| POST | `/salary/close?month=&total=` | Chốt bảng lương, `total` là tổng quỹ lương đã xem |
| POST | `/salary/reopen?month=` | Mở lại bảng lương đã chốt (chỉ `ADMIN`) |
| GET | `/salary/employer-costs?month=` | Bảo hiểm và kinh phí công đoàn công ty đóng, theo mã nhân viên |
| GET | `/salary/export?month=` | Bảng lương Excel |
| GET | `/salary/payslip?month=&employeeId=` | Phiếu lương PDF của một người |
| GET | `/payroll-settings` | Lịch sử cấu hình lương |
| GET | `/payroll-settings/effective?month=` | Cấu hình áp dụng cho một tháng |
| PUT | `/payroll-settings` | Thêm hoặc sửa mức của một tháng (chỉ `ADMIN`) |
| DELETE | `/payroll-settings/{YYYY-MM}` | Xóa một mức (chỉ `ADMIN`) |
| GET | `/audit-logs?group=&from=&to=&page=&size=` | Nhật ký đổi lương, đổi quyền và duyệt sửa thông tin cá nhân, mới nhất trước, mọi tham số đều tùy chọn (chỉ `ADMIN`) |
| GET | `/stats/employees/total` | Số nhân viên đang làm việc |
| GET | `/stats/attendance/top-overtime?month=` | 5 người tăng ca nhiều nhất |
| GET | `/stats/salary/total?month=` | Tổng quỹ lương |

Tham số `month` có dạng `YYYY-MM`, ví dụ `2026-11`.
