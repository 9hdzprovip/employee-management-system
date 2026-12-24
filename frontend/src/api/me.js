import { download, request } from "./http.js";

export const getMyProfile = () => request("/me/profile", { fallback: "Không thể tải hồ sơ" });
export const getMyAttendance = () => request("/me/attendance", { fallback: "Không thể tải dữ liệu chấm công" });
export const getMySalary = () => request("/me/salary", { fallback: "Không thể tải dữ liệu lương" });
export const downloadMyPayslip = (month) =>
    download(`/me/payslip?month=${encodeURIComponent(month)}`, "Không thể tải phiếu lương");
