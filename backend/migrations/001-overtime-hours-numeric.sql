-- Chỉ cần cho database tạo trước khi overtime_hours đổi từ INT sang NUMERIC.
-- Giờ tăng ca lẻ đã bị làm tròn trước đó không khôi phục được: cần tải lại file chấm công rồi tính lương lại.
ALTER TABLE attendance_monthly
    ALTER COLUMN overtime_hours TYPE NUMERIC(6,2);
