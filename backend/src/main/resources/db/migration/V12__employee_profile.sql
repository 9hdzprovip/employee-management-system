-- Giấy tờ và tài khoản ngân hàng. Để ở bảng riêng, vì hồ sơ trong employees được trả về cho nhiều trang.
CREATE TABLE employee_profiles (
    employee_id INT PRIMARY KEY,
    email VARCHAR(100),
    citizen_id VARCHAR(12),              -- Số CCCD, cũng là số định danh cá nhân
    citizen_id_issue_date DATE,
    citizen_id_issue_place VARCHAR(100),
    bank_name VARCHAR(100),
    bank_account_number VARCHAR(30),
    bank_account_holder VARCHAR(100),
    tax_code VARCHAR(12),                -- 10 chữ số, hoặc số định danh 12 chữ số

    CONSTRAINT uq_employee_profiles_citizen_id UNIQUE (citizen_id),
    CONSTRAINT uq_employee_profiles_tax_code UNIQUE (tax_code),
    CONSTRAINT fk_employee_profiles_employee FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE
);

CREATE TABLE dependents (
    id SERIAL PRIMARY KEY,
    employee_id INT NOT NULL,
    name VARCHAR(100) NOT NULL,
    relationship VARCHAR(20) NOT NULL,   -- CHILD / SPOUSE / PARENT / OTHER
    birth_date DATE NOT NULL,
    tax_code VARCHAR(12),                -- Mã số thuế hoặc số định danh, trẻ mới sinh có thể chưa có
    start_month VARCHAR(7) NOT NULL,     -- Tháng đầu tiên được giảm trừ, dạng 'YYYY-MM'
    end_month VARCHAR(7),                -- Tháng cuối cùng được giảm trừ, rỗng nghĩa là chưa kết thúc

    CONSTRAINT fk_dependents_employee FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE
);
CREATE INDEX idx_dependents_employee ON dependents (employee_id);
