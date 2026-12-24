CREATE TABLE base_salaries (
    id SERIAL PRIMARY KEY,
    employee_id INT NOT NULL,
    effective_month VARCHAR(7) NOT NULL,   -- Áp dụng trọn từ tháng này ('YYYY-MM') đến khi có mức mới
    amount NUMERIC(12,2) NOT NULL,

    UNIQUE (employee_id, effective_month),
    FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE
);

-- Dựng lại các lần đổi lương từ những bảng lương đã tính
INSERT INTO base_salaries (employee_id, effective_month, amount)
SELECT employee_id, month, base_salary
FROM (
    SELECT employee_id, month, base_salary,
           LAG(base_salary) OVER (PARTITION BY employee_id ORDER BY month) AS previous
    FROM (SELECT employee_id, month, MAX(base_salary) AS base_salary
          FROM salary_monthly GROUP BY employee_id, month) paid
) changes
WHERE previous IS NULL OR previous <> base_salary;

-- Mức hiện tại khác lần trả gần nhất: áp dụng từ tháng kế tiếp, để không làm đổi các tháng đã tính
INSERT INTO base_salaries (employee_id, effective_month, amount)
SELECT e.id, TO_CHAR(CAST(last_paid.month || '-01' AS DATE) + INTERVAL '1' MONTH, 'YYYY-MM'), e.base_salary
FROM employees e
JOIN (SELECT employee_id, MAX(month) AS month FROM salary_monthly GROUP BY employee_id) last_paid
    ON last_paid.employee_id = e.id
WHERE e.base_salary <> (SELECT MAX(s.base_salary) FROM salary_monthly s
                        WHERE s.employee_id = e.id AND s.month = last_paid.month);

-- Người chưa từng được tính lương: áp dụng từ tháng vào làm
INSERT INTO base_salaries (employee_id, effective_month, amount)
SELECT e.id, TO_CHAR(e.hire_date, 'YYYY-MM'), e.base_salary
FROM employees e
WHERE NOT EXISTS (SELECT 1 FROM salary_monthly s WHERE s.employee_id = e.id);

ALTER TABLE employees DROP COLUMN base_salary;
