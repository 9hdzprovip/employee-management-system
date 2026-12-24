-- Bảo hiểm và kinh phí công đoàn công ty đóng thêm cho từng dòng lương, không trừ vào lương.
-- Để riêng khỏi salary_lines vì các dòng ở đó phải cộng lại đúng bằng final_salary.
-- Bảng lương tính trước bản này không có dòng nào; tính lại lương thì có.
CREATE TABLE employer_costs (
    salary_id INT NOT NULL,
    line_order INT NOT NULL,             -- Từ 0
    kind VARCHAR(20) NOT NULL,           -- Tên trong EmployerCostKind
    label VARCHAR(100) NOT NULL,
    note VARCHAR(200),                   -- Cách tính, ví dụ '17,5% của 10.000.000'
    amount NUMERIC(12,2) NOT NULL,

    CONSTRAINT pk_employer_costs PRIMARY KEY (salary_id, line_order),
    CONSTRAINT fk_employer_costs_salary FOREIGN KEY (salary_id) REFERENCES salary_monthly(id) ON DELETE CASCADE
);
