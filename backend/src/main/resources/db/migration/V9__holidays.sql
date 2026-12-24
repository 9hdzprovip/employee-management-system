-- Ngày nghỉ lễ, do người dùng nhập theo thông báo hằng năm.
CREATE TABLE holidays (
    id SERIAL PRIMARY KEY,
    holiday_date DATE NOT NULL,
    name VARCHAR(100) NOT NULL,

    CONSTRAINT uq_holidays_date UNIQUE (holiday_date)
);
