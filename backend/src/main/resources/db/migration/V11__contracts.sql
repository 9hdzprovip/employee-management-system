CREATE TABLE contracts (
    id SERIAL PRIMARY KEY,
    employee_id INT NOT NULL,
    contract_number VARCHAR(50) NOT NULL,
    type VARCHAR(20) NOT NULL,           -- PROBATION (thử việc) / FIXED_TERM (xác định thời hạn) / INDEFINITE (không xác định thời hạn)
    start_date DATE NOT NULL,
    end_date DATE,                       -- Ngày cuối cùng còn hiệu lực, chỉ trống với INDEFINITE
    note VARCHAR(500),

    CONSTRAINT uq_contracts_number UNIQUE (contract_number),
    CONSTRAINT ck_contracts_end_date CHECK (
        (type = 'INDEFINITE' AND end_date IS NULL)
        OR (type IN ('PROBATION', 'FIXED_TERM') AND end_date IS NOT NULL AND end_date >= start_date)),
    -- Không ON DELETE CASCADE: xóa nhân viên không được làm mất hợp đồng
    CONSTRAINT fk_contracts_employee FOREIGN KEY (employee_id) REFERENCES employees(id)
);

CREATE INDEX idx_contracts_employee ON contracts (employee_id);
