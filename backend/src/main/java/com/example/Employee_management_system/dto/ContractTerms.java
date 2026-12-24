package com.example.Employee_management_system.dto;

import java.time.LocalDate;

/**
 * Hợp đồng của một người trong một tháng ảnh hưởng đến bảo hiểm và thuế thế nào.
 *
 * @param insuredFrom ngày đầu tiên trong tháng thuộc diện đóng bảo hiểm bắt buộc, null nếu cả tháng không thuộc diện
 * @param flatTax     khấu trừ thuế 10% trên thu nhập, thay cho biểu lũy tiến
 */
public record ContractTerms(LocalDate insuredFrom, boolean flatTax) {
}
