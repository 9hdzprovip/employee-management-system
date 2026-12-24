// src/api/attendance.js
import { readError } from "./http.js";

// Upload Excel file for attendance
export async function uploadAttendanceExcel(file, month) {
    const formData = new FormData();
    formData.append("file", file);
    formData.append("month", month);

    const res = await fetch("/attendance/upload", {
        method: "POST",
        body: formData,
    });

    if (!res.ok) {
        throw new Error(await readError(res, "Không thể upload file chấm công"));
    }
    return res.text();
}

// Get attendance by month
export async function getAttendanceByMonth(month) {
    const res = await fetch(`/attendance?month=${encodeURIComponent(month)}`);
    
    if (!res.ok) {
        throw new Error(await readError(res, "Không thể tải dữ liệu chấm công"));
    }
    return res.json();
}

