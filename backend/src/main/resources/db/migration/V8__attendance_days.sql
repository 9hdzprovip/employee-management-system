-- Chấm công từng ngày. attendance_monthly vẫn giữ số tổng, được tính từ bảng này.
-- Tháng nhập trước V8 chỉ có số tổng, muốn có từng ngày thì phải tải lại file chấm công.
CREATE TABLE attendance_days (
    id SERIAL PRIMARY KEY,
    employee_id INT NOT NULL,
    work_date DATE NOT NULL,
    status VARCHAR(10) NOT NULL,         -- WORK, LEAVE, ABSENT
    overtime_hours NUMERIC(4,2) DEFAULT 0 NOT NULL,

    CONSTRAINT uq_attendance_days UNIQUE (employee_id, work_date),
    CONSTRAINT ck_attendance_days_status CHECK (status IN ('WORK', 'LEAVE', 'ABSENT')),
    CONSTRAINT fk_attendance_days_employee FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE
);
CREATE INDEX idx_attendance_days_date ON attendance_days (work_date);
