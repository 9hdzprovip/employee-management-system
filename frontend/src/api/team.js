import { request } from "./http.js";

// Dữ liệu của các phòng mình quản lý. Backend tự biết đó là phòng nào, từ tài khoản đang đăng nhập.
export const getTeamMembers = () => request("/team/members", { fallback: "Không thể tải danh sách người trong phòng" });

export const getTeamAttendance = (month) =>
    request(`/team/attendance?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải dữ liệu chấm công" });

export const getTeamAttendanceDays = (employeeId, month) =>
    request(`/team/attendance/days?employeeId=${employeeId}&month=${encodeURIComponent(month)}`, { fallback: "Không thể tải chấm công từng ngày" });
