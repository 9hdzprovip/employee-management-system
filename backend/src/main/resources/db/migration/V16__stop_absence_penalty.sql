-- Bỏ tiền phạt nghỉ không phép: ngày đó vốn không được trả lương, và khoản 2 Điều 127 Bộ luật Lao động cấm
-- phạt tiền thay cho kỷ luật lao động. Từ nay không đặt được mức phạt mới.
-- Các tháng đã chốt giữ mức cũ, để mở lại rồi tính lại vẫn ra đúng số đã trả.
INSERT INTO payroll_settings (effective_month, standard_work_days, overtime_rate, absent_penalty, travel_allowance)
SELECT open_from.first_month, s.standard_work_days, s.overtime_rate, 0, s.travel_allowance
FROM (SELECT TO_CHAR(CAST(MAX(month) || '-01' AS DATE) + INTERVAL '1' MONTH, 'YYYY-MM') AS first_month
      FROM payroll_months WHERE closed_at IS NOT NULL) open_from
JOIN payroll_settings s
    ON s.effective_month = (SELECT MAX(p.effective_month) FROM payroll_settings p WHERE p.effective_month <= open_from.first_month)
WHERE s.effective_month <> open_from.first_month AND s.absent_penalty <> 0;

UPDATE payroll_settings SET absent_penalty = 0
WHERE effective_month > COALESCE((SELECT MAX(month) FROM payroll_months WHERE closed_at IS NOT NULL), '');
