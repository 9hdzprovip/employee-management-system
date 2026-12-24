CREATE TABLE accounts (
    id SERIAL PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,   -- Luôn lưu chữ thường
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL,              -- ADMIN / HR / EMPLOYEE
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    employee_id INT UNIQUE,                 -- Nhân viên sở hữu tài khoản, bắt buộc với EMPLOYEE

    FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE SET NULL
);
