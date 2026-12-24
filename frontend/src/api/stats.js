// src/api/stats.js
import { request } from "./http.js";

export const getTopOvertime = (month) =>
    request(`/stats/attendance/top-overtime?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải dữ liệu tăng ca" });

export const getTotalSalary = async (month) =>
    (await request(`/stats/salary/total?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải tổng quỹ lương" }))
        .totalSalary;
