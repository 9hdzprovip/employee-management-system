-- Lưu được giờ tăng ca lẻ. Giờ đã bị làm tròn trước đó không khôi phục được:
-- cần tải lại file chấm công rồi tính lương lại.
ALTER TABLE attendance_monthly ALTER COLUMN overtime_hours SET DATA TYPE NUMERIC(6,2);
