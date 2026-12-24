// src/utils/format.js

export const ROLE_LABELS = { ADMIN: "Quản trị viên", HR: "Nhân sự", EMPLOYEE: "Nhân viên" };

export function formatNumber(value, digits = 2) {
    return Number(value ?? 0).toLocaleString("vi-VN", { maximumFractionDigits: digits });
}

export function formatMoney(value) {
    return `${formatNumber(value, 0)} ₫`;
}

// Số tiền rút gọn cho thẻ số liệu và trục biểu đồ
export function formatMoneyShort(value) {
    const n = Number(value ?? 0);
    if (Math.abs(n) >= 1e9) return `${formatNumber(n / 1e9)} tỷ`;
    if (Math.abs(n) >= 1e6) return `${formatNumber(n / 1e6, 1)} triệu`;
    return formatNumber(n, 0);
}

// "2024-03-01" -> "01/03/2024"
export function formatDate(iso) {
    return iso ? iso.split("-").reverse().join("/") : "—";
}

// "2026-12" -> "12/2026"
export const formatMonth = formatDate;

export function employeeCode(id) {
    return `NV${String(id).padStart(3, "0")}`;
}

export function initials(name) {
    const words = String(name ?? "").trim().split(/\s+/);
    const last = words.at(-1)?.[0] ?? "?";
    return (words.length > 1 ? words[0][0] + last : last).toUpperCase();
}

// Bỏ dấu để tìm "nguyen" ra "Nguyễn"
export function searchable(text) {
    return String(text ?? "").normalize("NFD").replace(/\p{M}/gu, "").replace(/đ/gi, "d").toLowerCase();
}

export function shiftMonth(month, delta) {
    const [year, m] = month.split("-").map(Number);
    const date = new Date(year, m - 1 + delta, 1);
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}`;
}

export function currentMonth() {
    const now = new Date();
    return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, "0")}`;
}
