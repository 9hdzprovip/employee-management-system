import { download, request } from "./http.js";

export const calculateSalary = (month) =>
    request(`/salary/calculate?month=${encodeURIComponent(month)}`, { method: "POST", fallback: "Không thể tính lương" });

export const getSalaryByMonth = (month) =>
    request(`/salary?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải dữ liệu lương" });

// { [mã nhân viên]: [{ kind, label, note, amount }] }, phần công ty đóng thêm
export const getEmployerCosts = (month) =>
    request(`/salary/employer-costs?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải phần công ty đóng" });

// { month, closed, closedBy, closedAt }
export const getPayrollStatus = (month) =>
    request(`/salary/status?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải trạng thái bảng lương" });

// total: tổng quỹ lương đang hiện, để không chốt nhầm bảng lương vừa bị người khác tính lại
export const closePayroll = (month, total) =>
    request(`/salary/close?month=${encodeURIComponent(month)}&total=${total}`, { method: "POST", fallback: "Không thể chốt lương" });

export const reopenPayroll = (month) =>
    request(`/salary/reopen?month=${encodeURIComponent(month)}`, { method: "POST", fallback: "Không thể mở lại bảng lương" });

export const downloadPayroll = (month) =>
    download(`/salary/export?month=${encodeURIComponent(month)}`, "Không thể tải bảng lương");

export const downloadPayslip = (month, employeeId) =>
    download(`/salary/payslip?month=${encodeURIComponent(month)}&employeeId=${employeeId}`, "Không thể tải phiếu lương");
