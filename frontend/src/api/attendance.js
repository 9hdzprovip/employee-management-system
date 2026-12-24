// src/api/attendance.js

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
        const error = await res.text().catch(() => "Không thể upload file chấm công");
        throw new Error(error);
    }
    return res.text();
}

// Get attendance by month
export async function getAttendanceByMonth(month) {
    const res = await fetch(`/attendance?month=${encodeURIComponent(month)}`);
    
    if (!res.ok) {
        const error = await res.text().catch(() => "Không thể tải dữ liệu chấm công");
        throw new Error(error);
    }
    return res.json();
}

