// src/api/stats.js
import { readError } from "./http.js";

// Get total number of employees
export async function getTotalEmployees() {
    const res = await fetch("/stats/employees/total");
    
    if (!res.ok) {
        throw new Error(await readError(res, "Không thể tải tổng số nhân viên"));
    }
    const data = await res.json();
    return data.totalEmployees;
}

// Get top overtime employees for a month
export async function getTopOvertime(month) {
    const res = await fetch(`/stats/attendance/top-overtime?month=${encodeURIComponent(month)}`);
    
    if (!res.ok) {
        throw new Error(await readError(res, "Không thể tải dữ liệu tăng ca"));
    }
    return res.json();
}

// Get total salary cost for a month
export async function getTotalSalary(month) {
    const res = await fetch(`/stats/salary/total?month=${encodeURIComponent(month)}`);
    
    if (!res.ok) {
        throw new Error(await readError(res, "Không thể tải tổng quỹ lương"));
    }
    const data = await res.json();
    return data.totalSalary;
}

