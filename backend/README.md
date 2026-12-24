# Employee Management System (Back-end)

Back-end cho hệ thống **Quản lý nhân viên** (Project I kì 2025.1).  
Xây dựng bằng **Spring Boot + Spring Data JPA**, kết nối **PostgreSQL**, có kèm script tạo bảng và hỗ trợ thao tác dữ liệu nhân viên/chấm công/tính lương.

---

## 🚀 Công nghệ sử dụng

- Java **17**
- Spring Boot (**Web, Validation, Data JPA**)
- PostgreSQL (JDBC driver)
- Lombok
- Apache POI (làm việc với Excel: import/export nếu dự án có implement)

> Các dependency này được khai báo trong `pom.xml`. :contentReference[oaicite:1]{index=1}

---

## 📦 Chức năng (tổng quan)

Tuỳ theo các controller/service trong `src/`, backend thường phục vụ:
- Quản lý **nhân viên** (CRUD)
- Quản lý **chấm công theo tháng**
- Quản lý **lương theo tháng**
- (Tuỳ dự án) Import/Export Excel bằng Apache POI

Schema DB có 3 bảng chính: `employees`, `attendance_monthly`, `salary_monthly`. :contentReference[oaicite:2]{index=2}

---

## ✅ Yêu cầu trước khi chạy

- **JDK 17**
- **Maven** (hoặc dùng Maven Wrapper có sẵn `mvnw`)
- **PostgreSQL** (đang chạy local)

---

## ⚙️ Cấu hình database

### 1) Tạo database
Tạo DB tên: `employee_management` (hoặc đổi theo nhu cầu).

### 2) Tạo bảng
Chạy file SQL `QuanLyNhanVien.sql` để tạo bảng. :contentReference[oaicite:3]{index=3}

> Gợi ý (psql):
```bash
psql -U postgres -d employee_management -f QuanLyNhanVien.sql
