-- Nhật ký các thao tác làm đổi lương hoặc quyền. Chỉ thêm, không sửa, không xóa.
-- Cố ý không có khóa ngoại: dòng nhật ký phải còn lại khi tài khoản hoặc nhân viên bị xóa.
CREATE TABLE audit_logs (
    id BIGSERIAL PRIMARY KEY,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    actor_id INT,                        -- accounts.id của người làm, trống nếu hệ thống tự làm
    actor_username VARCHAR(50),          -- Bản sao tên đăng nhập lúc đó
    action VARCHAR(40) NOT NULL,         -- Tên trong AuditAction
    target_id VARCHAR(20) NOT NULL,      -- Mã tài khoản, nhân viên, phòng ban, hoặc tháng 'YYYY-MM'
    target VARCHAR(150) NOT NULL,        -- Bản sao tên của đối tượng lúc đó
    description VARCHAR(1000) NOT NULL
);

CREATE INDEX idx_audit_logs_created_at ON audit_logs (created_at);
