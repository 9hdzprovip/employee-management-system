import { request } from "./http.js";

export function uploadAttendanceExcel(file, month) {
    const body = new FormData();
    body.append("file", file);
    body.append("month", month);
    return request("/attendance/upload", { method: "POST", body, fallback: "Không thể tải lên file chấm công" });
}

export const getAttendanceDays = (employeeId, month) =>
    request(`/attendance/days?employeeId=${employeeId}&month=${encodeURIComponent(month)}`, { fallback: "Không thể tải chấm công từng ngày" });

export const getAttendanceByMonth = (month) =>
    request(`/attendance?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải dữ liệu chấm công" });
