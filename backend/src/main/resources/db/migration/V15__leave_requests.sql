-- Đơn nghỉ phép năm. Chỉ nghỉ cả ngày.
CREATE TABLE leave_requests (
    id SERIAL PRIMARY KEY,
    employee_id INT NOT NULL,
    from_date DATE NOT NULL,
    to_date DATE NOT NULL,
    reason VARCHAR(300) NOT NULL,
    status VARCHAR(10) NOT NULL,         -- PENDING, APPROVED, REJECTED, CANCELLED
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    decided_by VARCHAR(50),              -- Tên đăng nhập của người duyệt, từ chối hoặc hủy
    decided_at TIMESTAMP WITH TIME ZONE,
    decision_note VARCHAR(300),

    CONSTRAINT ck_leave_requests_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT ck_leave_requests_dates CHECK (from_date <= to_date),
    CONSTRAINT fk_leave_requests_employee FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE
);
CREATE INDEX idx_leave_requests_employee ON leave_requests (employee_id);

-- Các ngày làm việc của đơn đã duyệt. Đơn bị hủy thì xóa các ngày này.
-- Giữ riêng từng ngày để đổi lịch làm việc về sau không làm đổi số phép đã trừ.
CREATE TABLE leave_days (
    id SERIAL PRIMARY KEY,
    request_id INT NOT NULL,
    employee_id INT NOT NULL,
    leave_date DATE NOT NULL,

    CONSTRAINT uq_leave_days UNIQUE (employee_id, leave_date),
    CONSTRAINT fk_leave_days_request FOREIGN KEY (request_id) REFERENCES leave_requests(id) ON DELETE CASCADE,
    CONSTRAINT fk_leave_days_employee FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE
);
CREATE INDEX idx_leave_days_date ON leave_days (leave_date);

-- Số phép năm do nhân sự đặt riêng. Không có dòng thì hệ thống tự tính theo ngày vào làm.
CREATE TABLE leave_allowances (
    id SERIAL PRIMARY KEY,
    employee_id INT NOT NULL,
    allowance_year INT NOT NULL,
    days INT NOT NULL,

    CONSTRAINT uq_leave_allowances UNIQUE (employee_id, allowance_year),
    CONSTRAINT ck_leave_allowances_days CHECK (days BETWEEN 0 AND 60),
    CONSTRAINT fk_leave_allowances_employee FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE
);

-- REQUEST: ngày nghỉ ghi từ đơn đã duyệt
ALTER TABLE attendance_days DROP CONSTRAINT ck_attendance_days_source;
ALTER TABLE attendance_days ADD CONSTRAINT ck_attendance_days_source CHECK (source IN ('EXCEL', 'MACHINE', 'MANUAL', 'REQUEST'));
ALTER TABLE attendance_days DROP CONSTRAINT ck_attendance_days_issue;
ALTER TABLE attendance_days ADD CONSTRAINT ck_attendance_days_issue
    CHECK (issue IN ('MISSING_PUNCH', 'NO_PUNCH', 'REST_DAY', 'OVERTIME', 'LEAVE_CONFLICT', 'LEAVE_NO_REQUEST'));
