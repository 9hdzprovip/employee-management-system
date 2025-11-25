// src/api/stats.js

// Get total number of employees
export async function getTotalEmployees() {
    const res = await fetch("/stats/employees/total");
    
    if (!res.ok) {
        const error = await res.text().catch(() => "Không thể tải tổng số nhân viên");
        throw new Error(error);
    }
    const data = await res.json();
    return data.totalEmployees;
}

// Get top overtime employees for a month
export async function getTopOvertime(month) {
    const res = await fetch(`/stats/attendance/top-overtime?month=${encodeURIComponent(month)}`);
    
    if (!res.ok) {
        const error = await res.text().catch(() => "Không thể tải dữ liệu tăng ca");
        throw new Error(error);
    }
    return res.json();
}

// Get total salary cost for a month
export async function getTotalSalary(month) {
    const res = await fetch(`/stats/salary/total?month=${encodeURIComponent(month)}`);
    
    if (!res.ok) {
        const error = await res.text().catch(() => "Không thể tải tổng quỹ lương");
        throw new Error(error);
    }
    const data = await res.json();
    return data.totalSalary;
}

