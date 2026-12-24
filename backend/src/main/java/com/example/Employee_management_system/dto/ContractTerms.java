package com.example.Employee_management_system.dto;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Hợp đồng của một người trong một tháng ảnh hưởng đến bảo hiểm và thuế thế nào.
 *
 * @param insuredFrom ngày đầu tiên trong tháng thuộc diện đóng bảo hiểm bắt buộc, null nếu cả tháng không thuộc diện
 * @param flatTax     khấu trừ thuế 10% trên thu nhập, thay cho biểu lũy tiến
 */
public record ContractTerms(LocalDate insuredFrom, boolean flatTax) {

    /** Hợp đồng lao động thông thường, cũng dùng cho người chưa có hợp đồng nào trong hệ thống. */
    public static ContractTerms ordinary(YearMonth month) {
        return new ContractTerms(month.atDay(1), false);
    }
}
