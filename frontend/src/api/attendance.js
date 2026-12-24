import { request } from "./http.js";

function upload(url, file, month, fallback) {
    const body = new FormData();
    body.append("file", file);
    body.append("month", month);
    return request(url, { method: "POST", body, fallback });
}

export const uploadAttendanceExcel = (file, month) => upload("/attendance/upload", file, month, "Không thể tải lên file chấm công");

// Hai hàm trả về cùng một bản tóm tắt; xem trước thì chưa lưu gì
export const previewPunches = (file, month) => upload("/attendance/punches/preview", file, month, "Không thể đọc file của máy chấm công");
export const importPunches = (file, month) => upload("/attendance/punches", file, month, "Không thể nhập file của máy chấm công");

export const getAttendanceDays = (employeeId, month) =>
    request(`/attendance/days?employeeId=${employeeId}&month=${encodeURIComponent(month)}`, { fallback: "Không thể tải chấm công từng ngày" });

export const getAttendanceByMonth = (month) =>
    request(`/attendance?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải dữ liệu chấm công" });

// { issues: [ngày công cần kiểm tra], manualDays, totalsOnly }
export const getAttendanceReview = (month) =>
    request(`/attendance/review?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải các ngày cần kiểm tra" });

export const saveAttendanceDay = (dto) =>
    request("/attendance/days", { method: "PUT", json: dto, fallback: "Không thể lưu ngày công" });

export const confirmAttendanceDay = (employeeId, date) =>
    request(`/attendance/days/confirm?employeeId=${employeeId}&date=${date}`, { method: "POST", fallback: "Không thể xác nhận ngày công" });

export const deleteAttendanceDay = (employeeId, date) =>
    request(`/attendance/days?employeeId=${employeeId}&date=${date}`, { method: "DELETE", fallback: "Không thể xóa ngày công" });

export const getSchedule = () => request("/attendance/schedule", { fallback: "Không thể tải giờ làm việc" });

export const saveSchedule = (schedule) =>
    request("/attendance/schedule", { method: "PUT", json: schedule, fallback: "Không thể lưu giờ làm việc" });
