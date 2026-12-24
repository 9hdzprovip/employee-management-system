// src/api/salary.js
import { readError } from "./http.js";

// Calculate salary for a month
export async function calculateSalary(month) {
    const res = await fetch(`/salary/calculate?month=${encodeURIComponent(month)}`, {
        method: "POST",
    });

    if (!res.ok) {
        throw new Error(await readError(res, "Không thể tính lương"));
    }
    return res.text();
}

// Get salary by month
export async function getSalaryByMonth(month) {
    const res = await fetch(`/salary?month=${encodeURIComponent(month)}`);
    
    if (!res.ok) {
        throw new Error(await readError(res, "Không thể tải dữ liệu lương"));
    }
    return res.json();
}

