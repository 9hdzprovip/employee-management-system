-- PROBATION (thử việc) / ACTIVE (chính thức) / RESIGNED (đã nghỉ)
ALTER TABLE employees ADD COLUMN status VARCHAR(20) DEFAULT 'ACTIVE' NOT NULL;
-- Ngày làm việc cuối cùng, chỉ có khi status là RESIGNED
ALTER TABLE employees ADD COLUMN last_work_date DATE;
