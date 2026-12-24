import { request } from "./http.js";

export const calculateSalary = (month) =>
    request(`/salary/calculate?month=${encodeURIComponent(month)}`, { method: "POST", fallback: "Không thể tính lương" });

export const getSalaryByMonth = (month) =>
    request(`/salary?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải dữ liệu lương" });

// { month, closed, closedBy, closedAt }
export const getPayrollStatus = (month) =>
    request(`/salary/status?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải trạng thái bảng lương" });

// total: tổng quỹ lương đang hiện, để không chốt nhầm bảng lương vừa bị người khác tính lại
export const closePayroll = (month, total) =>
    request(`/salary/close?month=${encodeURIComponent(month)}&total=${total}`, { method: "POST", fallback: "Không thể chốt lương" });

export const reopenPayroll = (month) =>
    request(`/salary/reopen?month=${encodeURIComponent(month)}`, { method: "POST", fallback: "Không thể mở lại bảng lương" });
