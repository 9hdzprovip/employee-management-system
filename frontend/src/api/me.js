import { request } from "./http.js";

export const getMyProfile = () => request("/me/profile", { fallback: "Không thể tải hồ sơ" });
export const getMyAttendance = () => request("/me/attendance", { fallback: "Không thể tải dữ liệu chấm công" });
export const getMyAttendanceDays = (month) =>
    request(`/me/attendance/days?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải chấm công từng ngày" });
export const getMySalary = () => request("/me/salary", { fallback: "Không thể tải dữ liệu lương" });
