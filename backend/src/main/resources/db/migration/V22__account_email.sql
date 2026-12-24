-- Nơi nhận link đặt lại mật khẩu và thông báo. Cố ý không dùng employee_profiles.email: nhân sự sửa được
-- hồ sơ, nên dùng chung thì nhân sự lấy được tài khoản của quản trị viên.
ALTER TABLE accounts ADD COLUMN email VARCHAR(100);

-- Link đặt lại mật khẩu còn dùng được. Dùng xong, hoặc mật khẩu hay email đổi thì xóa.
CREATE TABLE password_resets (
    id SERIAL PRIMARY KEY,
    account_id INT NOT NULL,
    token_hash VARCHAR(64) NOT NULL,      -- SHA-256, để người đọc được database không dùng được link
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,

    CONSTRAINT uq_password_resets_token UNIQUE (token_hash),
    CONSTRAINT fk_password_resets_account FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE
);
CREATE INDEX idx_password_resets_account ON password_resets (account_id);
