import { request } from "./http.js";

// [{ effectiveMonth, standardWorkDays, travelAllowance, statutory, ... }], cũ nhất trước.
// statutory: có weekdayOvertimePercent, restDayOvertimePercent, holidayOvertimePercent, insuranceCeiling, unemploymentCeiling,
// personalDeduction, dependentDeduction. Mức cũ thì các số đó là null và có overtimeRate.
// absentPenalty chỉ khác 0 ở các mức cũ và không sửa được
export const getPayrollSettings = () => request("/payroll-settings", { fallback: "Không thể tải cấu hình lương" });

// Mức áp dụng cho một tháng
export const getPayrollSettingFor = (month) =>
    request(`/payroll-settings/effective?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải cấu hình lương" });

export const savePayrollSetting = (dto) =>
    request("/payroll-settings", { method: "PUT", json: dto, fallback: "Không thể lưu cấu hình lương" });

export const deletePayrollSetting = (effectiveMonth) =>
    request(`/payroll-settings/${effectiveMonth}`, { method: "DELETE", fallback: "Không thể xóa mức cấu hình" });
