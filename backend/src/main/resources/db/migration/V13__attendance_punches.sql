-- Số của nhân viên trên máy chấm công, lưu không có số 0 ở đầu. Để trống thì máy dùng mã nhân viên.
ALTER TABLE employees ADD COLUMN attendance_code VARCHAR(20);
ALTER TABLE employees ADD CONSTRAINT uq_employees_attendance_code UNIQUE (attendance_code);

ALTER TABLE attendance_days ADD COLUMN check_in TIME;
ALTER TABLE attendance_days ADD COLUMN check_out TIME;
-- Chỉ để xem, không trừ lương
ALTER TABLE attendance_days ADD COLUMN late_minutes INT DEFAULT 0 NOT NULL;
ALTER TABLE attendance_days ADD COLUMN early_minutes INT DEFAULT 0 NOT NULL;
-- EXCEL (file đã tổng hợp), MACHINE (máy chấm công), MANUAL (sửa tay, nhập lại từ máy không ghi đè)
ALTER TABLE attendance_days ADD COLUMN source VARCHAR(10) DEFAULT 'EXCEL' NOT NULL;
-- Lý do cần nhân sự kiểm tra, rỗng là không có vấn đề
ALTER TABLE attendance_days ADD COLUMN issue VARCHAR(20);
ALTER TABLE attendance_days ADD COLUMN note VARCHAR(200);
-- Tên đăng nhập của người sửa hoặc xác nhận
ALTER TABLE attendance_days ADD COLUMN edited_by VARCHAR(50);
ALTER TABLE attendance_days ADD CONSTRAINT ck_attendance_days_source CHECK (source IN ('EXCEL', 'MACHINE', 'MANUAL'));
ALTER TABLE attendance_days ADD CONSTRAINT ck_attendance_days_issue
    CHECK (issue IN ('MISSING_PUNCH', 'NO_PUNCH', 'REST_DAY', 'OVERTIME'));

-- Giờ làm việc chung của công ty, luôn chỉ có một dòng
CREATE TABLE work_schedule (
    id INT PRIMARY KEY,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    late_tolerance INT NOT NULL,         -- Số phút được đi muộn, về sớm
    working_days VARCHAR(7) NOT NULL,    -- Các thứ làm việc, 1 là thứ hai, 7 là chủ nhật

    CONSTRAINT ck_work_schedule_single CHECK (id = 1)
);
INSERT INTO work_schedule (id, start_time, end_time, late_tolerance, working_days)
VALUES (1, '08:00', '17:00', 5, '123456');
