// src/api/salary.js

// Calculate salary for a month
export async function calculateSalary(month) {
    const res = await fetch(`/salary/calculate?month=${encodeURIComponent(month)}`, {
        method: "POST",
    });

    if (!res.ok) {
        const error = await res.text().catch(() => "Không thể tính lương");
        throw new Error(error);
    }
    return res.text();
}

// Get salary by month
export async function getSalaryByMonth(month) {
    const res = await fetch(`/salary?month=${encodeURIComponent(month)}`);
    
    if (!res.ok) {
        const error = await res.text().catch(() => "Không thể tải dữ liệu lương");
        throw new Error(error);
    }
    return res.json();
}

