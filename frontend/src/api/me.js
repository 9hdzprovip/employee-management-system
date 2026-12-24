import { download, request } from "./http.js";

export const getMyProfile = () => request("/me/profile", { fallback: "Không thể tải hồ sơ" });
export const getMyAttendance = () => request("/me/attendance", { fallback: "Không thể tải dữ liệu chấm công" });
export const getMyAttendanceDays = (month) =>
    request(`/me/attendance/days?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải chấm công từng ngày" });
export const getMySalary = () => request("/me/salary", { fallback: "Không thể tải dữ liệu lương" });
export const getMyPersonalInfo = () => request("/me/personal-info", { fallback: "Không thể tải giấy tờ và tài khoản" });
export const getMyDependents = () => request("/me/dependents", { fallback: "Không thể tải người phụ thuộc" });
export const downloadMyPayslip = (month) =>
    download(`/me/payslip?month=${encodeURIComponent(month)}`, "Không thể tải phiếu lương");
