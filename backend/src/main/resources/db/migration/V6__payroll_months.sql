-- Trạng thái bảng lương của từng tháng. closed_at rỗng nghĩa là còn nháp.
CREATE TABLE payroll_months (
    month VARCHAR(7) PRIMARY KEY,
    closed_by VARCHAR(50),               -- Tên đăng nhập của người chốt
    closed_at TIMESTAMP WITH TIME ZONE
);
