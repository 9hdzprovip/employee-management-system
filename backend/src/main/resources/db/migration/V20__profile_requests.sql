-- Yêu cầu sửa thông tin cá nhân do nhân viên gửi, nhân sự duyệt thì hồ sơ mới đổi
CREATE TABLE profile_requests (
    id SERIAL PRIMARY KEY,
    employee_id INT NOT NULL,
    note VARCHAR(300),                   -- Lời nhắn của nhân viên
    status VARCHAR(10) NOT NULL,         -- PENDING, APPROVED, REJECTED, CANCELLED
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    decided_by VARCHAR(50),              -- Tên đăng nhập của người duyệt, từ chối hoặc rút
    decided_at TIMESTAMP WITH TIME ZONE,
    decision_note VARCHAR(300),

    CONSTRAINT ck_profile_requests_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT fk_profile_requests_employee FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE
);
CREATE INDEX idx_profile_requests_employee ON profile_requests (employee_id);

-- Mỗi dòng là một thông tin cần sửa. Yêu cầu được xử lý xong thì số giấy tờ và số tài khoản chỉ còn 4 số cuối.
CREATE TABLE profile_request_changes (
    id SERIAL PRIMARY KEY,
    request_id INT NOT NULL,
    field VARCHAR(30) NOT NULL,          -- Tên trong ProfileField
    new_value VARCHAR(100) NOT NULL,     -- Ngày ghi dạng yyyy-MM-dd

    CONSTRAINT uq_profile_request_changes UNIQUE (request_id, field),
    CONSTRAINT fk_profile_request_changes FOREIGN KEY (request_id) REFERENCES profile_requests(id) ON DELETE CASCADE
);
