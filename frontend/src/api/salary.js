import { request } from "./http.js";

export const calculateSalary = (month) =>
    request(`/salary/calculate?month=${encodeURIComponent(month)}`, { method: "POST", fallback: "Không thể tính lương" });

export const getSalaryByMonth = (month) =>
    request(`/salary?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải dữ liệu lương" });

// { month, closed, closedBy, closedAt }
export const getPayrollStatus = (month) =>
    request(`/salary/status?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải trạng thái bảng lương" });

export const closePayroll = (month) =>
    request(`/salary/close?month=${encodeURIComponent(month)}`, { method: "POST", fallback: "Không thể chốt lương" });

export const reopenPayroll = (month) =>
    request(`/salary/reopen?month=${encodeURIComponent(month)}`, { method: "POST", fallback: "Không thể mở lại bảng lương" });
