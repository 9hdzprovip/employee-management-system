// src/api/salary.js
import { request } from "./http.js";

export const calculateSalary = (month) =>
    request(`/salary/calculate?month=${encodeURIComponent(month)}`, { method: "POST", fallback: "Không thể tính lương" });

export const getSalaryByMonth = (month) =>
    request(`/salary?month=${encodeURIComponent(month)}`, { fallback: "Không thể tải dữ liệu lương" });
