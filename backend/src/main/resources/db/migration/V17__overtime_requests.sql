-- Đơn tăng ca, mỗi đơn một ngày. Mỗi người chỉ có một đơn chờ duyệt hoặc đã duyệt cho mỗi ngày (kiểm tra trong OvertimeService).
CREATE TABLE overtime_requests (
    id SERIAL PRIMARY KEY,
    employee_id INT NOT NULL,
    work_date DATE NOT NULL,
    hours DOUBLE PRECISION NOT NULL,
    reason VARCHAR(300) NOT NULL,
    status VARCHAR(10) NOT NULL,         -- PENDING, APPROVED, REJECTED, CANCELLED
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    decided_by VARCHAR(50),              -- Tên đăng nhập của người duyệt, từ chối hoặc hủy
    decided_at TIMESTAMP WITH TIME ZONE,
    decision_note VARCHAR(300),

    CONSTRAINT ck_overtime_requests_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT ck_overtime_requests_hours CHECK (hours > 0 AND hours <= 12),
    CONSTRAINT fk_overtime_requests_employee FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE
);
CREATE INDEX idx_overtime_requests_employee ON overtime_requests (employee_id, work_date);
CREATE INDEX idx_overtime_requests_date ON overtime_requests (work_date);

-- OVERTIME_NO_REQUEST: file Excel ghi giờ tăng ca nhiều hơn số giờ được duyệt
ALTER TABLE attendance_days DROP CONSTRAINT ck_attendance_days_issue;
ALTER TABLE attendance_days ADD CONSTRAINT ck_attendance_days_issue
    CHECK (issue IN ('MISSING_PUNCH', 'NO_PUNCH', 'REST_DAY', 'OVERTIME', 'LEAVE_CONFLICT', 'LEAVE_NO_REQUEST', 'OVERTIME_NO_REQUEST'));
