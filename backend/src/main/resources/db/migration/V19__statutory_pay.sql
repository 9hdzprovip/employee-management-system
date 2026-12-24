-- Cách tính lương mới: tăng ca theo hệ số, trừ bảo hiểm bắt buộc và thuế thu nhập cá nhân.
-- Mỗi mức cấu hình hoặc theo cách cũ (có overtime_rate), hoặc theo cách mới (có đủ bảy cột dưới đây).
ALTER TABLE payroll_settings ALTER COLUMN overtime_rate DROP NOT NULL;
ALTER TABLE payroll_settings ADD COLUMN weekday_overtime_percent NUMERIC(6,2);  -- % lương giờ
ALTER TABLE payroll_settings ADD COLUMN rest_day_overtime_percent NUMERIC(6,2);
ALTER TABLE payroll_settings ADD COLUMN holiday_overtime_percent NUMERIC(6,2);
ALTER TABLE payroll_settings ADD COLUMN insurance_ceiling NUMERIC(12,2);        -- Lương tối đa để đóng BHXH, BHYT
ALTER TABLE payroll_settings ADD COLUMN unemployment_ceiling NUMERIC(12,2);     -- Lương tối đa để đóng BHTN
ALTER TABLE payroll_settings ADD COLUMN personal_deduction NUMERIC(12,2);       -- Giảm trừ bản thân mỗi tháng
ALTER TABLE payroll_settings ADD COLUMN dependent_deduction NUMERIC(12,2);      -- Giảm trừ mỗi người phụ thuộc mỗi tháng

-- Áp dụng từ tháng sau tháng chốt lương gần nhất, và không sớm hơn 7/2026 vì các mức dưới đây có hiệu lực từ lúc đó.
-- Tháng đã chốt giữ cách tính cũ, để mở lại rồi tính lại vẫn ra đúng số đã trả.
INSERT INTO payroll_settings (effective_month, standard_work_days, overtime_rate, absent_penalty, travel_allowance)
SELECT open_from.first_month, s.standard_work_days, s.overtime_rate, s.absent_penalty, s.travel_allowance
FROM (SELECT GREATEST('2026-07', COALESCE(TO_CHAR(CAST(MAX(month) || '-01' AS DATE) + INTERVAL '1' MONTH, 'YYYY-MM'), '2026-07')) AS first_month
      FROM payroll_months WHERE closed_at IS NOT NULL) open_from
JOIN payroll_settings s
    ON s.effective_month = (SELECT MAX(p.effective_month) FROM payroll_settings p WHERE p.effective_month <= open_from.first_month)
WHERE s.effective_month <> open_from.first_month;

UPDATE payroll_settings SET
    overtime_rate = NULL,
    -- Mức thấp nhất theo Điều 98 Bộ luật Lao động
    weekday_overtime_percent = 150,
    rest_day_overtime_percent = 200,
    holiday_overtime_percent = 300,
    -- 20 lần mức tham chiếu 2.530.000 (Nghị định 161/2026/NĐ-CP)
    insurance_ceiling = 50600000,
    -- 20 lần lương tối thiểu tháng vùng I năm 2026 (Nghị định 293/2025/NĐ-CP). Công ty ở vùng khác thì sửa trong Cấu hình lương
    unemployment_ceiling = 106200000,
    -- Nghị quyết 110/2025/UBTVQH15
    personal_deduction = 15500000,
    dependent_deduction = 6200000
WHERE effective_month >= '2026-07'
  AND effective_month > COALESCE((SELECT MAX(month) FROM payroll_months WHERE closed_at IS NOT NULL), '');

ALTER TABLE payroll_settings ADD CONSTRAINT ck_payroll_settings_rules CHECK (
    (overtime_rate IS NOT NULL AND weekday_overtime_percent IS NULL AND rest_day_overtime_percent IS NULL
        AND holiday_overtime_percent IS NULL AND insurance_ceiling IS NULL AND unemployment_ceiling IS NULL
        AND personal_deduction IS NULL AND dependent_deduction IS NULL)
    OR (overtime_rate IS NULL AND weekday_overtime_percent IS NOT NULL AND rest_day_overtime_percent IS NOT NULL
        AND holiday_overtime_percent IS NOT NULL AND insurance_ceiling IS NOT NULL AND unemployment_ceiling IS NOT NULL
        AND personal_deduction IS NOT NULL AND dependent_deduction IS NOT NULL));

-- Ngày nghỉ bù cho ngày lễ trùng ngày nghỉ trong tuần: làm ngày này tính tăng ca như ngày nghỉ, không như ngày lễ
-- (khoản 3 Điều 55 Nghị định 145/2020/NĐ-CP)
ALTER TABLE holidays ADD COLUMN compensatory BOOLEAN DEFAULT FALSE NOT NULL;

-- Các thứ làm việc dùng khi chốt lương. Đổi lịch làm việc về sau không được làm đổi hệ số tăng ca của tháng đã trả.
ALTER TABLE payroll_months ADD COLUMN working_days VARCHAR(7);
