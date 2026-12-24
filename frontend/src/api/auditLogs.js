import { request } from "./http.js";

export const AUDIT_PAGE_SIZE = 50;

// { items, total, page, size }, mới nhất trước. group, from, to bỏ trống là không lọc; page đếm từ 0
export const getAuditLogs = ({ page, ...filters }) => {
    const given = Object.entries(filters).filter(([, value]) => value);
    return request(`/audit-logs?${new URLSearchParams([...given, ["page", page], ["size", AUDIT_PAGE_SIZE]])}`, { fallback: "Không thể tải nhật ký" });
};
