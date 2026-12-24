-- Các con số trong công thức lương, mỗi lần đổi là một dòng
CREATE TABLE payroll_settings (
    id SERIAL PRIMARY KEY,
    effective_month VARCHAR(7) NOT NULL,        -- Áp dụng trọn từ tháng này ('YYYY-MM') đến khi có mức mới
    standard_work_days NUMERIC(4,2) NOT NULL,   -- Số ngày công chuẩn của một tháng
    overtime_rate NUMERIC(12,2) NOT NULL,       -- Tiền một giờ tăng ca
    absent_penalty NUMERIC(12,2) NOT NULL,      -- Tiền phạt một ngày nghỉ không phép
    travel_allowance NUMERIC(12,2) NOT NULL,    -- Phụ cấp đi lại mỗi tháng

    CONSTRAINT uq_payroll_settings_month UNIQUE (effective_month),
    CONSTRAINT ck_payroll_settings_days CHECK (standard_work_days > 0)
);

-- Các số vốn viết cứng trong SalaryService, để tính lại tháng cũ vẫn ra kết quả cũ.
-- Dòng đầu tiên áp dụng cho cả những tháng trước tháng ghi ở đây.
INSERT INTO payroll_settings (effective_month, standard_work_days, overtime_rate, absent_penalty, travel_allowance)
VALUES ('2000-01', 26, 50000, 100000, 500000);
