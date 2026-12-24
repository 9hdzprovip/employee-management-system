CREATE TABLE employees (
    id SERIAL PRIMARY KEY,               -- Mã nhân viên (tự tăng, duy nhất)
    name VARCHAR(100) NOT NULL,          -- Họ tên nhân viên
    gender VARCHAR(10),                  -- Giới tính (nam / nữ)
    birth_date DATE,                     -- Ngày sinh
    phone VARCHAR(15),                   -- Số điện thoại

    position VARCHAR(50) NOT NULL,       -- Chức vụ
    base_salary NUMERIC(12,2) NOT NULL,  -- Lương cơ bản theo tháng
    hire_date DATE NOT NULL              -- Ngày vào làm
);
CREATE TABLE attendance_monthly (
    id SERIAL PRIMARY KEY,
    employee_id INT NOT NULL,            -- Liên kết tới employees.id
    month VARCHAR(7) NOT NULL,           -- Tháng dạng 'YYYY-MM'

    work_days INT DEFAULT 0,             -- Số ngày đi làm
    leave_days INT DEFAULT 0,            -- Số ngày nghỉ có phép
    absent_days INT DEFAULT 0,           -- Số ngày nghỉ không phép
    overtime_hours NUMERIC(6,2) DEFAULT 0,      -- Tổng giờ tăng ca

    FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE
);
CREATE TABLE salary_monthly (
    id SERIAL PRIMARY KEY,
    employee_id INT NOT NULL,            -- Liên kết tới employees.id
    month VARCHAR(7) NOT NULL,           -- Tháng tính lương

    base_salary NUMERIC(12,2) NOT NULL,      -- Lương cơ bản
    overtime_salary NUMERIC(12,2) DEFAULT 0, -- Tiền tăng ca
    absent_penalty NUMERIC(12,2) DEFAULT 0,  -- Tiền phạt nghỉ không phép

    final_salary NUMERIC(12,2) NOT NULL,     -- Lương cuối cùng

    FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE
);
