-- Từng khoản của một dòng lương. Khoản trừ là số âm, nên các dòng cộng lại đúng bằng final_salary.
CREATE TABLE salary_lines (
    salary_id INT NOT NULL,
    line_order INT NOT NULL,             -- Thứ tự trên phiếu lương, từ 0
    kind VARCHAR(20) NOT NULL,           -- Tên trong PayLineKind
    label VARCHAR(100) NOT NULL,
    note VARCHAR(200),                   -- Cách tính, ví dụ '8% của 10.000.000'
    amount NUMERIC(12,2) NOT NULL,

    CONSTRAINT pk_salary_lines PRIMARY KEY (salary_id, line_order),
    CONSTRAINT fk_salary_lines_salary FOREIGN KEY (salary_id) REFERENCES salary_monthly(id) ON DELETE CASCADE
);

-- Tách các bảng lương đã tính thành từng dòng. Phụ cấp đi lại trước đây chỉ nằm trong final_salary, nên là phần còn lại.
-- Không còn chấm công thì không tách được phụ cấp.
INSERT INTO salary_lines (salary_id, line_order, kind, label, amount)
SELECT s.id, 0, 'WORK',
       CASE WHEN a.id IS NULL THEN 'Lương theo ngày công và phụ cấp' ELSE 'Lương theo ngày công' END,
       CASE WHEN a.id IS NULL
            THEN s.final_salary - COALESCE(s.overtime_salary, 0) + COALESCE(s.absent_penalty, 0)
            ELSE ROUND(s.base_salary * (a.work_days + a.leave_days) / p.standard_work_days, 2) END
FROM salary_monthly s
JOIN payroll_settings p ON p.effective_month = COALESCE(
    (SELECT MAX(l.effective_month) FROM payroll_settings l WHERE l.effective_month <= s.month),
    (SELECT MIN(f.effective_month) FROM payroll_settings f))
LEFT JOIN attendance_monthly a ON a.id = (
    SELECT MAX(m.id) FROM attendance_monthly m WHERE m.employee_id = s.employee_id AND m.month = s.month);

-- Số thứ tự là số dòng đã có, vì có người không có tăng ca hoặc phụ cấp
INSERT INTO salary_lines (salary_id, line_order, kind, label, amount)
SELECT s.id, (SELECT COUNT(*) FROM salary_lines l WHERE l.salary_id = s.id), 'OVERTIME', 'Tiền tăng ca', s.overtime_salary FROM salary_monthly s WHERE s.overtime_salary <> 0;

INSERT INTO salary_lines (salary_id, line_order, kind, label, amount)
SELECT s.id, (SELECT COUNT(*) FROM salary_lines l WHERE l.salary_id = s.id), 'ALLOWANCE', 'Phụ cấp đi lại',
       s.final_salary - COALESCE(s.overtime_salary, 0) + COALESCE(s.absent_penalty, 0) - w.amount
FROM salary_monthly s JOIN salary_lines w ON w.salary_id = s.id AND w.line_order = 0
WHERE s.final_salary - COALESCE(s.overtime_salary, 0) + COALESCE(s.absent_penalty, 0) <> w.amount;

INSERT INTO salary_lines (salary_id, line_order, kind, label, amount)
SELECT s.id, (SELECT COUNT(*) FROM salary_lines l WHERE l.salary_id = s.id), 'PENALTY', 'Phạt nghỉ không phép', -s.absent_penalty FROM salary_monthly s WHERE s.absent_penalty <> 0;

-- Phụ cấp, thưởng và khấu trừ của từng người, tính vào lương từ start_month đến hết end_month
CREATE TABLE pay_items (
    id SERIAL PRIMARY KEY,
    employee_id INT NOT NULL,
    kind VARCHAR(20) NOT NULL,           -- ALLOWANCE / BONUS / DEDUCTION
    name VARCHAR(100) NOT NULL,
    amount NUMERIC(12,2) NOT NULL,       -- Tiền mỗi tháng, luôn dương
    start_month VARCHAR(7) NOT NULL,
    end_month VARCHAR(7),                -- Tháng cuối cùng được tính, trống nếu chưa kết thúc
    taxable BOOLEAN NOT NULL,            -- Có tính vào thu nhập chịu thuế
    part_of_wage BOOLEAN NOT NULL,       -- Phụ cấp lương: tính vào lương đóng bảo hiểm và lương giờ tăng ca

    CONSTRAINT ck_pay_items_amount CHECK (amount > 0),
    CONSTRAINT ck_pay_items_months CHECK (end_month IS NULL OR end_month >= start_month),
    CONSTRAINT ck_pay_items_flags CHECK (kind = 'ALLOWANCE' OR (part_of_wage = FALSE AND (kind = 'BONUS' OR taxable = FALSE))),
    CONSTRAINT fk_pay_items_employee FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE
);

CREATE INDEX idx_pay_items_employee ON pay_items (employee_id);
